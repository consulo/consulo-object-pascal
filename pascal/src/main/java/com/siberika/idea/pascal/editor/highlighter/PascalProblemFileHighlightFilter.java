package com.siberika.idea.pascal.editor.highlighter;

import com.siberika.idea.pascal.PascalFileType;
import consulo.virtualFileSystem.VirtualFile;

import java.util.function.Predicate;

public class PascalProblemFileHighlightFilter implements Predicate<VirtualFile> {
    @Override
    public boolean test(VirtualFile virtualFile) {
        return virtualFile.getFileType() == PascalFileType.INSTANCE;
    }
}
