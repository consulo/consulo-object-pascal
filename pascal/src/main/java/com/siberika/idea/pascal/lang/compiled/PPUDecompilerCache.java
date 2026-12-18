package com.siberika.idea.pascal.lang.compiled;

import com.google.common.cache.CacheBuilder;
import com.google.common.cache.CacheLoader;
import com.google.common.cache.LoadingCache;
import com.siberika.idea.pascal.PPUFileType;
import com.siberika.idea.pascal.PascalException;
import com.siberika.idea.pascal.PascalRTException;
import com.siberika.idea.pascal.jps.sdk.PascalSdkUtil;
import com.siberika.idea.pascal.jps.util.SysUtils;
import com.siberika.idea.pascal.module.ModuleService;
import com.siberika.idea.pascal.sdk.BasePascalSdkType;
import com.siberika.idea.pascal.sdk.FPCSdkType;
import com.siberika.idea.pascal.util.StrUtil;
import consulo.application.ReadAction;
import consulo.application.progress.ProgressManager;
import consulo.component.ProcessCanceledException;
import consulo.content.bundle.Sdk;
import consulo.language.util.ModuleUtilCore;
import consulo.logging.Logger;
import consulo.module.Module;
import consulo.module.content.layer.OrderEnumerator;
import consulo.object.pascal.localize.ObjectPascalLocalize;
import consulo.object.pascal.module.extension.ObjectPascalModuleExtension;
import consulo.util.io.FileUtil;
import consulo.virtualFileSystem.VirtualFile;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.io.File;
import java.io.IOException;
import java.text.ParseException;
import java.util.Objects;
import java.util.concurrent.TimeUnit;

/**
 * @author George Bakhtadze
 * @since 2013-11-26
 */
public class PPUDecompilerCache implements PascalCachingUnitDecompiler {
    private static final Logger LOG = Logger.getInstance(PPUDecompilerCache.class);

    private static final String PPUDUMP_OPTIONS_COMMON = "-Vhisd";
    private static final String PPUDUMP_OPTIONS_FORMAT = "-Fx";
    private static final String PPUDUMP_OPTIONS_VERSION = "-V";
    private static final String PPUDUMP_VERSION_MIN = "2.7.1";

    private final Module module;
    private final Sdk sdk;
    private final LoadingCache<Key, PPUDumpParser.Section> cache;

    PPUDecompilerCache(@NotNull Module module, @Nullable Sdk sdk) {
        this.module = module;
        this.sdk = sdk != null ? sdk : ModuleUtilCore.getSdk(module, ObjectPascalModuleExtension.class);
        this.cache = CacheBuilder.newBuilder().expireAfterAccess(2, TimeUnit.HOURS).build(new Loader());
    }

    @Override
    public String getSource(@NotNull VirtualFile virtualFile) {
        final PPUDumpParser.Section contents = getContents(virtualFile.getNameWithoutExtension(), virtualFile);
        return contents != null ? contents.getResult() : "";
    }

    PPUDumpParser.Section getContents(@NotNull String unitName, @Nullable VirtualFile virtualFile) {
        ProgressManager.checkCanceled();
        VirtualFile file = virtualFile;
        if (null == file) {
            file = retrieveFile(module, unitName);
        }
        if (file != null) {
            try {
                String name = getKey(file.getName());
                final Key key = new Key(file);
                PPUDumpParser.Section section = cache.get(key);
                if (section.isError()) {
                    LOG.info("ERROR: Invalidating ppu cache for key: " + name);
                    cache.invalidate(key);
                }
                return section;
            } catch (Exception e) {
                if (e.getCause() instanceof ProcessCanceledException) {
                    throw (ProcessCanceledException) e.getCause();
                } else {
                    LOG.info(String.format("Error: Exception while decompiling unit '%s': %s", unitName, e.getMessage()), e);
                    return new PPUDumpParser.Section(ObjectPascalLocalize.decompileUnknownException(e.getMessage()));
                }
            }
        }
        return new PPUDumpParser.Section(ObjectPascalLocalize.decompileUnitNotFound(unitName));
    }

    private class Loader extends CacheLoader<Key, PPUDumpParser.Section> {
        @Override
        public PPUDumpParser.Section load(@NotNull Key key) {
            File ppuDump = null;
            String xml = "";
            try {
                ppuDump = retrievePpuDump(key.getKey());
                xml = retrieveXml(key.getKey(), key.file, ppuDump);
                if (xml != null) {
                    return PPUDumpParser.parse(xml, PPUDecompilerCache.this);
                } else {
                    return new PPUDumpParser.Section(ObjectPascalLocalize.decompileEmptyResult());
                }
            } catch (PascalRTException e) {
                LOG.info("Exception: " + e.getMessage(), e);
                return new PPUDumpParser.Section(e.getMessage());
            } catch (IOException e) {
                LOG.info("I/O error: " + e.getMessage(), e);
                return new PPUDumpParser.Section(ObjectPascalLocalize.decompileIoError());
            } catch (ParseException e) {
                LOG.info("Parse error: " + e.getMessage(), e);
                String ver = getPPUDumpVersion(ppuDump);
                if (ver.compareTo(PPUDUMP_VERSION_MIN) < 0) {
                    return new PPUDumpParser.Section(ObjectPascalLocalize.decompileVersionError(ver, PPUDUMP_VERSION_MIN));
                } else {
                    return new PPUDumpParser.Section(ObjectPascalLocalize.decompileParseError(xml));
                }
            } catch (PascalException e1) {
                return new PPUDumpParser.Section(e1.getMessage());
            } catch (ProcessCanceledException e) {
                throw e;
            } catch (Exception e) {
                LOG.info("Unknown error: " + e.getMessage(), e);
                return new PPUDumpParser.Section(ObjectPascalLocalize.decompileUnknownError(StrUtil.limit(xml, 2048)));
            }
        }
    }

    String retrieveXml(String key, VirtualFile file, File ppuDump) throws IOException, PascalException {
        ModuleService.getInstance(module).ensureCache(module, false);
        if (file != null) {
            return SysUtils.runAndGetStdOut(sdk.getHomePath(), ppuDump.getCanonicalPath(), SysUtils.LONG_TIMEOUT, PPUDUMP_OPTIONS_COMMON, PPUDUMP_OPTIONS_FORMAT, file.getPath());
        } else {
            throw new PascalRTException(ObjectPascalLocalize.decompileFileNotfound(key));
        }
    }

    File retrievePpuDump(String key) throws IOException {
        if (null == sdk) { throw new PascalRTException(ObjectPascalLocalize.decompileWrongSdk()); }
        if ((sdk.getHomePath() == null) || !(sdk.getSdkType() instanceof FPCSdkType)) {
            throw new PascalRTException(ObjectPascalLocalize.decompileWrongSdktype());
        }
        File ppuDump = BasePascalSdkType.getDecompilerCommand(sdk, PascalSdkUtil.getPPUDumpExecutable(sdk.getHomePath() != null ? sdk.getHomePath() : ""));
        if (!ppuDump.isFile() || !ppuDump.canExecute()) {
            throw new PascalRTException(ObjectPascalLocalize.decompileWrongPpudump(ppuDump.getCanonicalPath()));
        }
        return ppuDump;
    }

    private static String getPPUDumpVersion(File ppuDump) {
        String res = "";
        try {
            res = SysUtils.runAndGetStdOut(ppuDump.getParent(), ppuDump.getCanonicalPath(), SysUtils.SHORT_TIMEOUT, PPUDUMP_OPTIONS_COMMON, PPUDUMP_OPTIONS_VERSION);
            if (res != null) {
                int i1 = res.indexOf("Version");
                int i2 = res.indexOf("\n");
                if ((i1 < res.length()) && (i2 > i1)) {
                    res = res.substring(i1 + 8, i2);
                }
            }
        } catch (Exception e) {
            LOG.info("Error: " + e.getMessage(), e);
        }
        return res;
    }

    VirtualFile retrieveFile(Module module, String unitName) {
        VirtualFile file = module.getComponent(ModuleService.class).getFileByUnitName(unitName);
        return file != null ? file : findInClassRoots(module, unitName);
    }

    @Nullable
    private static VirtualFile findInClassRoots(Module module, String unitName) {
        String fileName = unitName + "." + PPUFileType.INSTANCE.getDefaultExtension();
        return ReadAction.compute(() -> {
            for (VirtualFile root : OrderEnumerator.orderEntries(module).recursively().classes().getRoots()) {
                if (!root.isDirectory()) {
                    continue;
                }
                VirtualFile child = root.findChild(fileName);
                if (child == null) {
                    for (VirtualFile candidate : root.getChildren()) {
                        if (fileName.equalsIgnoreCase(candidate.getName())) {
                            child = candidate;
                            break;
                        }
                    }
                }
                if (child != null && !child.isDirectory()) {
                    return child;
                }
            }
            return null;
        });
    }

    // TODO: use full file name as key to avoid using wrong file in case of .ppu with the same name in different modules
    private String getKey(String unitName) {
        return FileUtil.getNameWithoutExtension(unitName);
    }

    private static class Key {
        private final VirtualFile file;

        private Key(VirtualFile file) {
            this.file = file;
        }

        public String getKey() {
            return file.getName();
        }

        @Override
        public boolean equals(Object o) {
            if (this == o) return true;
            if (o == null || getClass() != o.getClass()) return false;
            Key key1 = (Key) o;
            return getKey().equals(key1.getKey());
        }

        @Override
        public int hashCode() {
            return Objects.hash(getKey());
        }
    }
}
