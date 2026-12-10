package com.siberika.idea.pascal.util;

import com.siberika.idea.pascal.lang.psi.PasModule;
import consulo.annotation.access.RequiredReadAction;
import consulo.annotation.access.RequiredWriteAction;
import consulo.codeEditor.Editor;
import consulo.codeEditor.ScrollType;
import consulo.document.Document;
import consulo.document.util.TextRange;
import consulo.language.codeStyle.CodeStyleManager;
import consulo.language.editor.template.Template;
import consulo.language.editor.template.TemplateBuilderFactory;
import consulo.language.editor.template.TextExpression;
import consulo.language.psi.*;
import consulo.localize.LocalizeValue;
import consulo.object.pascal.localize.ObjectPascalLocalize;
import consulo.project.Project;
import consulo.undoRedo.CommandProcessor;
import consulo.undoRedo.UndoConfirmationPolicy;
import consulo.util.lang.StringUtil;
import org.jetbrains.annotations.NotNull;

import java.util.HashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * @author George Bakhtadze
 * @since 2015-12-08
 */
public class DocUtil {
    public static final Pattern RE_LF = Pattern.compile("\n");
    public static final Pattern RE_WHITESPACE = Pattern.compile("\\s");
    public static final Pattern RE_SEMICOLON = Pattern.compile(";");
    private static final Map<String, String> DUP_MAP = getDupMap();
    public static final String PLACEHOLDER_CARET = "__CARET__";
    private static final int SPACES = 3;

    private static Map<String, String> getDupMap() {
        HashMap<String, String> res = new HashMap<>();
        res.put("()", "(");                                         // don't add "()" if there is already "("
        res.put(";", ";");
        res.put("end", "end");
        res.put("end;", "end");
        return res;
    }

    // Adjusts content and inserts it into document placing cursor to placeholder position
    public static void adjustDocument(Editor editor, int offset, String content) {
        final Document document = editor.getDocument();
        int caretOffset = content.indexOf(PLACEHOLDER_CARET);
        content = content.replaceAll(PLACEHOLDER_CARET, "");
        adjustDocument(document, offset, content);
        if (caretOffset >= 0) {
            editor.getCaretModel().moveToOffset(offset + caretOffset);
            editor.getScrollingModel().scrollToCaret(ScrollType.MAKE_VISIBLE);
        }
    }

    // Adjusts content and inserts it into document
    public static void adjustDocument(Document document, int offset, String content) {
        document.insertString(offset, adjustContent(document, offset, content));
    }

    // for each entry in DUP_MAP if content ends with key and document starts with value truncate content by key length
    private static String adjustContent(Document document, int offset, String content) {
        for (Map.Entry<String, String> entry : DUP_MAP.entrySet()) {
            String trimmedContent = StringUtil.trimTrailing(content);
            if (trimmedContent.endsWith(entry.getKey())) {
                TextRange r = TextRange.from(offset, entry.getValue().length() + SPACES);
                if (r.getEndOffset() > document.getTextLength()) {
                    r = TextRange.create(r.getStartOffset(), document.getTextLength());
                }
                String trimmedDoc = StringUtil.trimStart(document.getText(r), " ");
                if (trimmedDoc.startsWith(entry.getValue())) {
                    return content.substring(0, trimmedContent.length() - entry.getKey().length());
                }
            }
        }
        return content;
    }

    public static void reformatInSeparateCommand(@NotNull final Project project, @NotNull final PsiFile file, @NotNull final Editor editor) {
        runCommandLaterInWriteAction(project, ObjectPascalLocalize.actionReformat(), () -> {
            PsiElement el = file.findElementAt(editor.getCaretModel().getOffset());
            el = PsiUtil.skipToExpressionParent(el);
            PsiManager manager = el != null ? el.getManager() : null;
            if (el != null && manager != null) {
                CodeStyleManager.getInstance(manager).reformatRange(file, el.getTextRange().getStartOffset(), el.getTextRange().getEndOffset(), true);
            }
        });
    }

    @RequiredReadAction
    public static void reformat(@NotNull final PsiElement block, boolean inSeparateCommand) {
        Runnable r = getReformatCode(block);
        if (inSeparateCommand) {
            runCommandLaterInWriteAction(block.getProject(), ObjectPascalLocalize.actionReformat(), r);
        } else {
            r.run();
        }
    }

    private static Runnable getReformatCode(final PsiElement element) {
        return () -> {
            PsiManager manager = element.getManager();
            PsiElement parent = element.getParent();
            if (manager != null && parent != null && parent.getNode() != null) {
                CodeStyleManager.getInstance(manager).reformatNewlyAddedElement(parent.getNode(), element.getNode());
            }
        };
    }

    public static int expandRangeEnd(Document doc, int endOffset, Pattern pattern) {
        while ((endOffset < doc.getTextLength()) && (pattern.matcher(doc.getText(TextRange.create(endOffset, endOffset + 1)))).matches()) {
            endOffset++;
        }
        return endOffset;
    }

    // Expands range's start for symbols matching pattern
    public static int expandRangeStart(Document doc, int start, Pattern pattern) {
        while ((start > 0) && (pattern.matcher(doc.getText(TextRange.create(start - 1, start)))).matches()) {
            start--;
        }
        return start;
    }

    public static void reformatRange(final PasModule module, final int start, final int end) {
        runCommandLaterInWriteAction(module.getProject(), ObjectPascalLocalize.actionReformat(), () -> {
            PsiManager manager = module.getManager();
            if (manager != null) {
                CodeStyleManager.getInstance(manager).reformatRange(module, start, end, true);
            }
        });
    }

    public static void runCommandLaterInWriteAction(@NotNull final Project project, @NotNull final LocalizeValue name, @RequiredWriteAction final Runnable runnable) {
        CommandProcessor.getInstance().newCommand()
            .project(project)
            .name(name)
            .undoConfirmationPolicy(UndoConfirmationPolicy.DO_NOT_REQUEST_CONFIRMATION)
            .inWriteAction()
            .inLater()
            .run(runnable);
    }

    public static Document getDocument(PsiElement parent) {
        PsiFile file = parent != null ? parent.getContainingFile() : null;
        return file != null ? PsiDocumentManager.getInstance(parent.getProject()).getDocument(file) : null;
    }

    public static Template createTemplate(String template, Map<String, String> defaults, boolean inline) {
        Template tpl = TemplateBuilderFactory.getInstance().createRawTemplate("", template, "");
        tpl.setToIndent(false);
        tpl.setToReformat(false);
        for (int i = 0; i < tpl.getSegmentsCount(); i++) {
            String varName = tpl.getSegmentName(i);
            String def = defaults != null ? defaults.get(varName) : null;
            TextExpression expr = new TextExpression(def != null ? def : "");

            tpl.addVariable(varName, expr, expr, true, false);
        }
        tpl.parseSegments();
        tpl.setInline(inline);
        return tpl;
    }

    private static final Pattern PATTERN_TEMPLATE_VARIABLE = Pattern.compile("\\$\\w+\\$");

    // Removes all template variables from the given range of the document
    public static void removeTemplateVariables(Document document, TextRange textRange) {
        String text = document.getText(textRange);
        Matcher m = PATTERN_TEMPLATE_VARIABLE.matcher(text);
        int offs = textRange.getStartOffset();
        while (m.find()) {
            //ranges.add(TextRange.create(m.start(), m.end()));
            int len = m.end() - m.start();
            document.deleteString(offs + m.start(), offs + m.end());
            offs -= len;
        }
    }

    private static final Pattern EMPTY_TEXT = Pattern.compile("(\\s*(\\{.*}|\\(\\*.*\\*\\)))*\\s*");

    @RequiredReadAction
    public static boolean isFirstOnLine(Editor editor, PsiElement element) {
        Document d = editor.getDocument();
        int offs = element.getTextRange().getStartOffset();
        int line = d.getLineNumber(offs);
        int lineStart = d.getLineStartOffset(line);
        String text = d.getText(TextRange.create(lineStart, offs));
        return EMPTY_TEXT.matcher(text).matches();
    }

    @RequiredReadAction
    public static boolean isSingleLine(@NotNull Document document, @NotNull PsiElement element) {
        return isSingleLine(document, element.getTextRange());
    }

    public static boolean isSingleLine(@NotNull Document document, @NotNull TextRange range) {
        return document.getLineNumber(range.getStartOffset()) == document.getLineNumber(range.getEndOffset());
    }

    @RequiredReadAction
    public static boolean isLineEmpty(Document document, PsiFile file, int line) {
        int start = document.getLineStartOffset(line);
        int end = document.getLineEndOffset(line);
        return file.findElementAt(start) instanceof PsiWhiteSpace whiteSpace && whiteSpace == file.findElementAt(end);
    }

    public static String getWholeLineAt(Document doc, int offset) {
        return getWholeLine(doc, doc.getLineNumber(offset));
    }

    public static String getWholeLine(Document doc, int line) {
        int st = doc.getLineStartOffset(line);
        int end = doc.getLineEndOffset(line);
        return doc.getText(TextRange.create(st, end));
    }

    @RequiredReadAction
    public static String getLocation(Document doc, PsiElement element) {
        int line = doc.getLineNumber(element.getTextRange().getStartOffset());
        PsiFile file = element.getContainingFile();
        String name = file != null ? file.getName() : "-";
        return String.format("%s:%d", name, line + 1);
    }

    @RequiredReadAction
    public static Integer getElementLine(PsiElement element) {
        PsiFile file = element.getContainingFile();
        Document doc = file != null ? PsiDocumentManager.getInstance(element.getProject()).getDocument(file) : null;
        return doc != null ? doc.getLineNumber(element.getTextRange().getStartOffset()) : null;
    }
}
