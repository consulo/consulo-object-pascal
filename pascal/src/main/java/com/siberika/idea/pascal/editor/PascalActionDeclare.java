package com.siberika.idea.pascal.editor;

import com.google.common.collect.ImmutableMap;
import com.google.common.collect.Iterables;
import com.siberika.idea.pascal.ide.actions.SectionToggle;
import com.siberika.idea.pascal.lang.PascalDocumentationProvider;
import com.siberika.idea.pascal.lang.context.ContextUtil;
import com.siberika.idea.pascal.lang.psi.*;
import com.siberika.idea.pascal.lang.psi.impl.PasField;
import com.siberika.idea.pascal.lang.psi.impl.PascalExpression;
import com.siberika.idea.pascal.util.*;
import consulo.application.ApplicationManager;
import consulo.codeEditor.Editor;
import consulo.component.ProcessCanceledException;
import consulo.document.Document;
import consulo.document.RangeMarker;
import consulo.document.util.TextRange;
import consulo.fileEditor.FileEditorManager;
import consulo.language.ast.ASTNode;
import consulo.language.ast.TokenSet;
import consulo.language.editor.WriteCommandAction;
import consulo.language.editor.inspection.LocalQuickFix;
import consulo.language.editor.inspection.ProblemDescriptor;
import consulo.language.editor.intention.*;
import consulo.language.editor.template.Template;
import consulo.language.editor.template.TemplateManager;
import consulo.language.editor.template.TemplateState;
import consulo.language.editor.template.event.TemplateEditingListener;
import consulo.language.impl.ast.TreeUtil;
import consulo.language.psi.PsiDocumentManager;
import consulo.language.psi.PsiElement;
import consulo.language.psi.PsiFile;
import consulo.language.psi.util.PsiTreeUtil;
import consulo.localize.LocalizeValue;
import consulo.logging.Logger;
import consulo.navigation.OpenFileDescriptorFactory;
import consulo.object.pascal.localize.ObjectPascalLocalize;
import consulo.object.pascal.psi.PasBaseReferenceExpr;
import consulo.project.Project;
import consulo.util.collection.SmartList;
import consulo.util.lang.Pair;
import consulo.util.lang.StringUtil;
import jakarta.annotation.Nonnull;
import jakarta.annotation.Nullable;

import java.util.*;

/**
 * @author George Bakhtadze
 * @since 2013-10-06
 */
public abstract class PascalActionDeclare implements LocalQuickFix {

    private static final Logger LOG = Logger.getInstance(PascalActionDeclare.class.getName());

    private static final int MAX_SECTION_LEVELS = 20;
    final List<FixActionData> fixActionDataArray;
    @Nonnull
    private final LocalizeValue actionName;
    protected final String type;
    protected final PsiElement scope;
    private static final String TPL_VAR_RETURN_TYPE = "RETURN_TYPE";

    private static final String TPL_VAR_CODE = "CODE";
    public static final String TPL_VAR_NAME = "NAME";
    private static final String TPL_VAR_TYPE = "TYPE";
    private static final String TPL_VAR_TYPES = "TYPE";
    private static final String TPL_VAR_ARGS = "ARG";
    private static final String TPL_VAR_CONST_EXPR = "CONST_EXPR";
    private static final String TPL_VAR_PARAMS = "PARAMS";

    abstract void calcData(final PsiFile file, final FixActionData data);

    PascalActionDeclare(@Nonnull LocalizeValue actionName, PsiElement element, String entityName, String type, PsiElement scope) {
        this.actionName = actionName;
        this.type = type;
        this.scope = scope;
        this.fixActionDataArray = new SmartList<>(data(element, entityName));
    }

    private FixActionData data(PsiElement element, String entityName) {
        return new FixActionData(element, entityName);
    }

    void addData(FixActionData data) {
        fixActionDataArray.add(data);
    }

    protected void onInvoke() {
    }

    @Nonnull
    @Override
    public LocalizeValue getName() {
        return actionName;
    }

    @Override
    public void applyFix(Project project, ProblemDescriptor descriptor) {
        Editor editor = descriptor.getEditor();
        PsiFile file = descriptor.getFile();
        onInvoke();
        final Document document = editor.getDocument();
        ApplicationManager.getApplication().invokeLater(() -> {
            final List<FixActionData> sorted = new SmartList<>(fixActionDataArray);
            Collections.sort(sorted);
            final RangeMarker marker = document.createRangeMarker(editor.getCaretModel().getOffset(), editor.getCaretModel().getOffset());
            applyFrom(project, editor, file, marker, sorted, 0, null, new boolean[1], new Editor[1]);
        });
    }

    /**
     * Applies the actions starting from the given one. An action which changes another file stops the pass: the editor of
     * that file is opened first, and the rest is applied once it is there.
     *
     * @param opened the editor opened for the action at {@code from}, {@code null} when the pass starts from scratch
     */
    private void applyFrom(
        Project project,
        Editor editor,
        PsiFile file,
        RangeMarker marker,
        List<FixActionData> sorted,
        int from,
        @Nullable Editor opened,
        boolean[] templated,
        Editor[] globalTemplateEditor
    ) {
        Document document = editor.getDocument();
        int[] waitingIndex = {-1};
        WriteCommandAction.runWriteCommandAction(project, () -> {
                for (int i = from; i < sorted.size(); i++) {
                    final FixActionData actionData = sorted.get(i);
                    boolean resumed = i == from && opened != null;
                    if (!resumed) {
                        calcData(file, actionData);
                        templated[0] =
                            templated[0] | (actionData.dataType == FixActionData.DataType.TEMPLATE) | (actionData.dataType == FixActionData.DataType.COMPLEX_TEMPLATE);
                    }
                    if (!StringUtil.isEmpty(actionData.text)) {
                        Document doc = DocUtil.getDocument(actionData.parent);
                        final Editor edit;
                        if ((doc != null) && (doc != document)) {                                        // Another document, open editor
                            if (!resumed) {
                                waitingIndex[0] = i;
                                return;
                            }
                            edit = opened;
                        }
                        else {
                            if (actionData.parent.getContainingFile() != file) {
                                EditorUtil.showErrorHint(ObjectPascalLocalize.actionErrorCantmodify(), EditorUtil.getHintPos(editor));
                                // Another file without document
                                return;

                            }
                            doc = document;
                            edit = editor;
                        }
                        if (actionData.dataType == FixActionData.DataType.COMPLEX_TEMPLATE) {
                            globalTemplateEditor[0] = edit;
                        }
                        if (doc.isWritable()) {
                            doModify(
                                project,
                                edit,
                                doc,
                                actionData,
                                new PreserveCaretTemplateAdapter(editor, file, marker, actionData.parent, PascalActionDeclare.this)
                            );
                            if ((actionData.dataType == FixActionData.DataType.TEXT) && (globalTemplateEditor[0] == null)) {
                                DocUtil.reformat(actionData.parent, true);
                            }
                        }
                        else {
                            EditorUtil.showErrorHint(ObjectPascalLocalize.actionErrorCantmodify(), EditorUtil.getHintPos(edit));
                        }
                    }
                }
                if (globalTemplateEditor[0] != null) {
                    FixActionData globalTemplateData = sorted.iterator().next();
                    handleGlobalTemplateEditor(project, globalTemplateEditor[0], globalTemplateData,
                        new PreserveCaretTemplateAdapter(editor, file, marker, globalTemplateData.parent, PascalActionDeclare.this)
                    );
                }
                if (!templated[0]) {
                    afterExecution(editor, file, null);
                }
            }
        );
        int index = waitingIndex[0];
        if (index < 0) {
            return;
        }
        FixActionData waiting = sorted.get(index);
        FileEditorManager.getInstance(project).openTextEditorAsync(
            OpenFileDescriptorFactory.getInstance(project)
                .newBuilder(waiting.parent.getContainingFile().getVirtualFile())
                .offset(waiting.offset)
                .build(), true
        ).whenCompleteAsync((otherEditor, error) -> {
            if (error != null || otherEditor == null || otherEditor.isDisposed() || project.isDisposed() || editor.isDisposed()) {
                return;
            }
            applyFrom(project, editor, file, marker, sorted, index, otherEditor, templated, globalTemplateEditor);
        }, project.getUIAccess());
    }

    public void afterExecution(Editor editor, PsiFile file, TemplateState state) {
    }

    private void handleGlobalTemplateEditor(
        Project project,
        final Editor editor,
        final FixActionData data,
        final TemplateEditingListener templateEditingListener
    ) {
        final TemplateManager templateManager = TemplateManager.getInstance(project);
        final Template template = DocUtil.createTemplate(data.parent.getText(), data.variableDefaults, true);
        DocUtil.removeTemplateVariables(editor.getDocument(), data.parent.getTextRange());
        editor.getCaretModel().moveToOffset(data.parent.getTextRange().getStartOffset());
        templateManager.startTemplate(editor, template, false, null, templateEditingListener);
    }

    private void doModify(
        final Project project,
        final Editor editor,
        final Document doc,
        final FixActionData actionData,
        final TemplateEditingListener templateEditingListener
    ) {
        final TemplateManager templateManager = TemplateManager.getInstance(project);
        final Template template = actionData.dataType == FixActionData.DataType.TEMPLATE ? DocUtil.createTemplate(
            actionData.text,
            actionData.variableDefaults,
            false
        ) : null;
        actionData.offset = DocUtil.expandRangeStart(doc, actionData.offset, DocUtil.RE_WHITESPACE);
        cutLFs(doc, actionData);
        if (editor != null) {
            if (template != null) {
                editor.getCaretModel().moveToOffset(actionData.offset);
                templateManager.startTemplate(editor, template, templateEditingListener);
            }
            else {
                DocUtil.adjustDocument(editor, actionData.offset, actionData.text);
            }
        }
        else {
            DocUtil.adjustDocument(doc, actionData.offset, actionData.text.replace(DocUtil.PLACEHOLDER_CARET, ""));
        }
        PsiDocumentManager.getInstance(project).commitDocument(doc);
    }

    private void cutLFs(Document document, FixActionData data) {
        if (StringUtil.isEmpty(data.text)) {
            return;
        }
        final int MAX = 2;
        int l = Math.max(0, data.offset - MAX);
        int r = Math.min(document.getTextLength(), data.offset + 1 + MAX);
        String chars = document.getText(TextRange.create(l, r));
        // get text [offset - MAX, offset + MAX]
        // remove from data.text start sequence of linefeeds if it present both at data.text start and text starting back from offset
        // remove from data.text end sequence of linefeeds if it present both at data.text end and text starting from offset
        // TODO: possible reference chars[-1]?
        int cl = 0;
        while ((cl < Math.min(MAX, Math.min(data.offset - l, data.text.length())))
            && (chars.charAt(data.offset - l - cl - 1) == '\n') && (data.text.charAt(cl) == '\n')) {
            cl++;
        }
        int cr = 0;
        while ((cr < Math.min(MAX, Math.min(chars.length() - r + data.offset + 1, data.text.length() - cl)))
            && (chars.charAt(r - data.offset - 1 + cr) == '\n') && (data.text.charAt(data.text.length() - 1 - cr) == '\n')) {
            cr++;
        }
        data.text = data.text.substring(cl, data.text.length() - cr - cl);
    }

    @Override
    public boolean startInWriteAction() {
        return false;
    }

    // Fills data parent and offset and returns True if section for new member already exists
    private static boolean fillMemberPlace(
        PsiElement scope,
        FixActionData data,
        PasField.Visibility targetVisibility,
        PasField.FieldType type,
        Class<? extends PsiElement> sectionClass,
        Class<? extends PsiElement> sectionItemClass
    ) {
        if (scope instanceof PascalStructType) {
            data.text = "\n" + PLACEHOLDER_DATA;
            data.parent = scope;
            Pair<Integer, Boolean> res = PosUtil.findPosInStruct((PascalStructType) scope, type, targetVisibility);
            data.offset = res.first;
            return res.second;
        }
        else if (scope instanceof PsiFile) {
            return fillParent(scope, data, sectionClass, sectionItemClass);
        }
        return false;
    }

    private static PsiElement getScope(PsiFile file, PsiElement scope) {
        return (scope instanceof PascalStructType) ? scope : file;
    }

    String calcType(FixActionData data) {
        if (type != null) {
            return type;
        }
        String res = "T";
        if (ContextUtil.isAssignLeftPart(data.element)) {
            String type = PascalExpression.calcAssignStatementType(PsiUtil.skipToExpressionParent(data.element));
            res = type != null ? type : res;
        }
        String type = PascalExpression.calcFormalParameterType(data.element);
        res = type != null ? type : res;
        return res;
    }

    public static class ActionCreateParameter extends PascalActionDeclare {
        private FixActionData otherSectionData = null;
        private PascalRoutine routine;

        public ActionCreateParameter(PsiElement element, String name, PsiElement scope) {
            super(ObjectPascalLocalize.actionCreateParameter(), element, name, null, scope);
        }

        @Override
        protected void onInvoke() {
            if (scope instanceof PascalRoutine) {
                routine = (PascalRoutine) scope;
                PsiElement other = SectionToggle.retrieveDeclaration((PascalRoutine) scope, true);
                if (other instanceof PascalRoutine) {
                    if (!SectionToggle.hasParametersOrReturnType((PascalRoutine) scope) && SectionToggle.hasParametersOrReturnType((PascalRoutine) other)) {
                        routine = (PascalRoutine) other;
                    }
                    else {
                        otherSectionData = new FixActionData(fixActionDataArray.get(0));
                        otherSectionData.parent = other;
                        addData(otherSectionData);
                    }
                }
            }
        }

        @Override
        void calcData(final PsiFile file, final FixActionData data) {
            if (null == routine) {
                return;
            }
            final String tpl = "%s: $%s$";
            if (data == otherSectionData) {
                routine = (PascalRoutine) data.parent;
            }
            PasFormalParameterSection section = routine.getFormalParameterSection();
            if (section != null) {
                data.parent = section;
                if (section.getFormalParameterList().isEmpty()) {
                    data.offset = section.getTextRange().getStartOffset() + 1;
                    data.text = tpl;
                }
                else {
                    List<PasFormalParameter> params = section.getFormalParameterList();
                    data.offset = params.get(params.size() - 1).getTextRange().getEndOffset();
                    data.text = "; " + tpl;
                }
            }
            else if (routine.getNameIdentifier() != null) {
                data.parent = routine;
                data.offset = routine.getNameIdentifier().getTextRange().getEndOffset();
                data.text = "(" + tpl + ")";
            }
            if (data.parent != null) {
                data.text = String.format(data.text, data.name, TPL_VAR_TYPE);
                data.variableDefaults = StrUtil.getParams(Collections.singletonList(Pair.create(TPL_VAR_TYPE, calcType(data))));
                if (otherSectionData != null) {          // Modify both sections
                    data.parent = data.element.getContainingFile();
                    if (data == otherSectionData) {
                        data.dataType = FixActionData.DataType.COMPLEX_TEMPLATE;
                    }
                }
                else {
                    data.dataType = FixActionData.DataType.TEMPLATE;
                }
            }
        }
    }

    public static class ActionCreateVar extends PascalActionDeclare {
        ActionCreateVar(@Nonnull LocalizeValue name, PascalNamedElement element, PsiElement scope, String type) {
            super(name, element, element.getName(), type, scope);
        }

        public ActionCreateVar(@Nonnull LocalizeValue name, PsiElement element, String varName, PsiElement scope, String type) {
            super(name, element, varName, type, scope);
        }

        @Override
        void calcData(final PsiFile file, final FixActionData data) {
            String prefix = "";
            if (!fillMemberPlace(
                getScope(file, scope),
                data,
                PasField.Visibility.PRIVATE,
                PasField.FieldType.VARIABLE,
                PasVarSection.class,
                null
            )) {
                prefix = "\nvar ";
            }
            if (data.parent != null) {
                if (data.name != null) {
                    data.createTemplate(
                        data.text.replace(PLACEHOLDER_DATA, String.format("%s%s: $%s$;", prefix, data.name, TPL_VAR_TYPE)),
                        StrUtil.getParams(Collections.singletonList(Pair.create(TPL_VAR_TYPE, calcType(data))))
                    );
                }
                else {
                    List<Pair<String, String>> tplParams = new ArrayList<>(2);
                    tplParams.add(Pair.create(TPL_VAR_NAME, "name"));
                    tplParams.add(Pair.create(TPL_VAR_TYPE, calcType(data)));
                    data.createTemplate(
                        data.text.replace(PLACEHOLDER_DATA, String.format("%s$%s$: $%s$;", prefix, TPL_VAR_NAME, TPL_VAR_TYPE)),
                        StrUtil.getParams(tplParams)
                    );
                }
            }
        }

    }

    public static class ActionCreateVarHP extends ActionCreateVar implements HighPriorityAction {
        ActionCreateVarHP(@Nonnull LocalizeValue name, PascalNamedElement element, PsiElement scope, String defaultType) {
            super(name, element, scope, defaultType);
        }
    }

    public static LocalQuickFix newActionCreateVar(
        @Nonnull LocalizeValue message,
        PascalNamedElement namedElement,
        PsiElement scope,
        boolean priority,
        String defaultType
    ) {
        if (priority) {
            return new PascalActionDeclare.ActionCreateVarHP(message, namedElement, scope, defaultType);
        }
        else {
            return new PascalActionDeclare.ActionCreateVar(message, namedElement, scope, defaultType);
        }
    }

    public static class ActionCreateField extends PascalActionDeclare {
        protected ActionCreateField(@Nonnull LocalizeValue name, String type, PascalNamedElement element, @Nonnull PsiElement scope) {
            super(name, element, element.getName(), type, scope);
        }

        @Override
        void calcData(final PsiFile file, final FixActionData data) {
            if (fillMemberPlace(scope, data, PasField.Visibility.PRIVATE, PasField.FieldType.VARIABLE, PasVarSection.class, null)) {
                data.text =
                    data.text.replace(PLACEHOLDER_DATA, String.format("F%s: $%s$;", StringUtil.capitalize(data.name), TPL_VAR_TYPE));
                data.dataType = FixActionData.DataType.COMPLEX_TEMPLATE;
            }
            data.variableDefaults = StrUtil.getParams(Collections.singletonList(Pair.create(TPL_VAR_TYPE, calcType(data))));
        }
    }

    static class ActionCreateProperty extends PascalActionDeclare {
        private FixActionData varData;

        ActionCreateProperty(@Nonnull LocalizeValue name, PascalNamedElement element, String type, @Nonnull PsiElement scope) {
            super(name, element, element.getName(), type, scope);
            varData = new FixActionData(element);
            addData(varData);
        }

        @Override
        void calcData(final PsiFile file, final FixActionData data) {
            if (data == varData) {
                if (fillMemberPlace(scope, data, PasField.Visibility.PRIVATE, PasField.FieldType.VARIABLE, PasVarSection.class, null)) {
                    data.text =
                        data.text.replace(PLACEHOLDER_DATA, String.format("F%s: $%s$;", StringUtil.capitalize(data.name), TPL_VAR_TYPE));
                    data.dataType = FixActionData.DataType.COMPLEX_TEMPLATE;
                }
            }
            else {
                if (fillMemberPlace(scope, data, PasField.Visibility.PUBLIC, PasField.FieldType.PROPERTY, PasVarSection.class, null)) {
                    data.text = data.text.replace(
                        PLACEHOLDER_DATA,
                        String.format("property %1$s: $%2$s$ read F%1$s write F%1$s;", StringUtil.capitalize(data.name), TPL_VAR_TYPE)
                    );
                }
            }
            data.variableDefaults = StrUtil.getParams(Collections.singletonList(Pair.create(TPL_VAR_TYPE, calcType(data))));
        }
    }

    public static class ActionCreatePropertyHP extends ActionCreateProperty implements HighPriorityAction {
        protected ActionCreatePropertyHP(@Nonnull LocalizeValue name, PascalNamedElement element, String type, @Nonnull PsiElement scope) {
            super(name, element, type, scope);
        }
    }

    public static LocalQuickFix newActionCreateProperty(
        @Nonnull LocalizeValue message,
        PascalNamedElement namedElement,
        String type,
        PsiElement scope,
        boolean priority
    ) {
        if (priority) {
            return new PascalActionDeclare.ActionCreatePropertyHP(message, namedElement, type, scope);
        }
        else {
            return new PascalActionDeclare.ActionCreateProperty(message, namedElement, type, scope);
        }
    }

    static class ActionCreateConst extends PascalActionDeclare {
        ActionCreateConst(@Nonnull LocalizeValue name, PascalNamedElement element, PsiElement scope) {
            super(name, element, element.getName(), null, scope);
        }

        @Override
        void calcData(final PsiFile file, final FixActionData data) {
            String prefix = "";
            if (!fillMemberPlace(
                getScope(file, scope),
                data,
                PasField.Visibility.PRIVATE,
                PasField.FieldType.CONSTANT,
                PasConstSection.class,
                PasConstDeclaration.class
            )) {
                prefix = "\nconst ";
            }
            if (data.parent != null) {
                data.createTemplate(data.text.replace(
                    PLACEHOLDER_DATA,
                    String.format("%s%s = $%s$;", prefix, data.name, TPL_VAR_CONST_EXPR)
                ), null);
            }
        }

    }

    public static class ActionCreateConstHP extends ActionCreateConst implements HighPriorityAction {
        ActionCreateConstHP(@Nonnull LocalizeValue name, PascalNamedElement element, PsiElement scope) {
            super(name, element, scope);
        }
    }

    public static class ActionCreateConstLP extends ActionCreateConst implements LowPriorityAction {
        ActionCreateConstLP(@Nonnull LocalizeValue name, PascalNamedElement element, PsiElement scope) {
            super(name, element, scope);
        }
    }

    public static LocalQuickFix newActionCreateConst(PascalNamedElement namedElement, PsiElement scope, boolean priority) {
        LocalizeValue name = scope instanceof PascalStructType
            ? ObjectPascalLocalize.actionCreateNestedconst()
            : ObjectPascalLocalize.actionCreateConst();
        if (priority) {
            return new PascalActionDeclare.ActionCreateConstHP(name, namedElement, scope);
        }
        else {
            return new PascalActionDeclare.ActionCreateConstLP(name, namedElement, scope);
        }
    }

    public static class ActionCreateEnum extends PascalActionDeclare {
        public ActionCreateEnum(@Nonnull LocalizeValue name, PascalNamedElement element, PsiElement scope) {
            super(name, element, element.getName(), null, scope);
        }

        @Override
        void calcData(final PsiFile file, final FixActionData data) {
            PasEnumType enumType = (PasEnumType) scope;
            PsiElement last = PsiUtil.sortByStart(
                Iterables.getLast(enumType.getNamedIdentDeclList(), null),
                Iterables.getLast(enumType.getExpressionList(), null),
                false
            ).getFirst();
            data.parent = enumType;
            data.offset = -1;
            if (last != null) {
                data.createTemplate(", " + data.name, null);
                data.offset = last.getTextRange().getEndOffset();
            }
            else {
                data.createTemplate(data.name, null);
                ASTNode rParen = enumType.getNode().findChildByType(PasTypes.RPAREN);
                if (rParen != null) {
                    data.offset = rParen.getTextRange().getStartOffset();
                }
            }
        }
    }

    static class ActionCreateType extends PascalActionDeclare {
        ActionCreateType(@Nonnull LocalizeValue name, PascalNamedElement element, PsiElement scope) {
            super(name, element, element.getName(), null, scope);
        }

        @Override
        void calcData(final PsiFile file, final FixActionData data) {
            String prefix = "";
            if (!fillMemberPlace(
                getScope(file, scope),
                data,
                PasField.Visibility.PRIVATE,
                PasField.FieldType.TYPE,
                PasTypeSection.class,
                PasTypeDeclaration.class
            )) {
                prefix = "\ntype ";
            }
            if (data.parent != null) {
                data.createTemplate(
                    data.text.replace(PLACEHOLDER_DATA, String.format("%s%s = $%s$;", prefix, data.name, TPL_VAR_TYPE)),
                    null
                );
            }
        }
    }

    public static class ActionCreateTypeHP extends ActionCreateType implements HighPriorityAction {
        ActionCreateTypeHP(@Nonnull LocalizeValue name, PascalNamedElement element, PsiElement scope) {
            super(name, element, scope);
        }
    }

    public static class ActionCreateTypeLP extends ActionCreateType implements LowPriorityAction {
        ActionCreateTypeLP(@Nonnull LocalizeValue name, PascalNamedElement element, PsiElement scope) {
            super(name, element, scope);
        }
    }

    public static LocalQuickFix newActionCreateType(PascalNamedElement namedElement, PsiElement scope, boolean priority) {
        LocalizeValue name = scope instanceof PascalStructType
            ? ObjectPascalLocalize.actionCreateNestedtype()
            : ObjectPascalLocalize.actionCreateType();
        if (priority) {
            return new PascalActionDeclare.ActionCreateTypeHP(name, namedElement, scope);
        }
        else {
            return new PascalActionDeclare.ActionCreateTypeLP(name, namedElement, scope);
        }
    }

    public static class ActionCreateRoutine extends PascalActionDeclare {
        private final PsiElement callScope;
        private final PascalNamedElement namedElement;
        private final PasClassPropertySpecifier propertySpecifier;

        ActionCreateRoutine(
            @Nonnull LocalizeValue name,
            PascalNamedElement element,
            PsiElement scope,
            PsiElement callScope,
            PasClassPropertySpecifier propertySpecifier
        ) {
            super(name, element, element.getName(), null, scope);
            this.callScope = callScope;
            this.namedElement = element;
            this.propertySpecifier = propertySpecifier;
        }

        @Override
        void calcData(final PsiFile file, final FixActionData data) {
            String inferredType = null;
            if (type != null) {
                inferredType = type;
            }
            else if (propertySpecifier != null) {
                PasClassProperty prop = (PasClassProperty) propertySpecifier.getParent();
                inferredType = prop.getTypeID() != null ? prop.getTypeID().getText() : null;
            }
            else {
                PsiElement parent = PsiUtil.skipToExpressionParent(namedElement);
                if (parent instanceof PasAssignPart) {
                    inferredType = PascalExpression.calcAssignExpectedType(parent.getParent());
                    inferredType = inferredType != null ? inferredType : "";
                }
                else if (parent instanceof PasArgumentList) {
                    inferredType = PascalExpression.calcFormalParameterType(parent);
                }
            }
            if ((scope instanceof PascalStructType) && (null == callScope)) {
                addToInterface(data, inferredType);
            }
            else {
                addToImplementation(data, inferredType);
            }
        }

        private void addToImplementation(FixActionData data, String returnType) {
            PsiElement block = getBlock(data);
            if (block != null) {
                data.offset = block.getTextRange().getStartOffset();
                data.parent = block.getParent();
                Pair<String, Map<String, String>> arguments = calcArguments(data);
                String params = (arguments.second != null) && (arguments.second.size() > 0) ? arguments.first : "";
                String prefix = scope instanceof PascalStructType ? ((PascalStructType) scope).getCanonicalTypeName() + "." : "";
                if (returnType != null) {
                    arguments.getSecond().put(TPL_VAR_RETURN_TYPE, returnType);
                    data.createTemplate(String.format("\n\nfunction %s%s(%s): $%s$;\nbegin\n$%s$\nend;",
                        prefix, data.name, arguments.getFirst(), TPL_VAR_RETURN_TYPE, TPL_VAR_CODE
                    ), arguments.getSecond());
                }
                else {
                    data.createTemplate(String.format("\n\nprocedure %s%s(%s);\nbegin\n$%s$\nend;",
                        prefix, data.name, params, TPL_VAR_CODE
                    ), arguments.getSecond());
                }
            }
        }

        private PsiElement getBlock(FixActionData data) {
            PsiElement block;
            if (scope instanceof PasRoutineImplDecl) {
                block = scope;
            }
            else {
                block = (callScope instanceof PascalRoutine) ? callScope : PsiTreeUtil.getParentOfType(data.element, PasBlockBody.class);
            }
            if (block instanceof PascalRoutine) {
                Iterator<PsiElement> commentElements =
                    PascalDocumentationProvider.findElementCommentElements(block.getContainingFile(), block).iterator();
                if (commentElements.hasNext()) {
                    block = commentElements.next();
                }
            }
            return block != null ? block : PsiTreeUtil.getParentOfType(data.element, PasCompoundStatement.class);
        }

        private void addToInterface(FixActionData data, String returnType) {
            fillMemberPlace(scope, data, PasField.Visibility.PUBLIC, PasField.FieldType.ROUTINE, null, null);
            Pair<String, Map<String, String>> arguments;
            if (propertySpecifier != null) {
                if (ContextUtil.isPropertyGetter(propertySpecifier)) {
                    Map<String, String> defaults = new HashMap<>();
                    arguments = Pair.create("", defaults);
                }
                else {
                    Map<String, String> defaults = ImmutableMap.of(TPL_VAR_TYPE, returnType);
                    arguments = Pair.create(String.format("const value: $%s$", TPL_VAR_TYPE), defaults);
                    returnType = null;
                }
            }
            else {
                arguments = calcArguments(data);
            }
            if (returnType != null) {
                arguments.getSecond().put(TPL_VAR_RETURN_TYPE, returnType);
                data.createTemplate(String.format("\nfunction %s(%s): $%s$;",
                    data.name, arguments.getFirst(), TPL_VAR_RETURN_TYPE
                ), arguments.getSecond());
            }
            else {
                data.createTemplate(String.format("\nprocedure %s(%s);", data.name, arguments.getFirst()), arguments.getSecond());
            }
        }

        private Pair<String, Map<String, String>> calcArguments(FixActionData data) {
            PasExpr expression = PsiTreeUtil.getParentOfType(data.element, PasExpr.class);
            StringBuilder params = new StringBuilder();
            Map<String, String> defaults = new HashMap<>();
            if ((expression != null) && (expression.getNextSibling() instanceof PasArgumentList)) {
                PasArgumentList args = (PasArgumentList) expression.getNextSibling();
                int count = 0;
                for (PasExpr expr : args.getExprList()) {
                    if (count != 0) {
                        params.append("; ");
                    }
                    params.append("const $")
                        .append(TPL_VAR_ARGS)
                        .append(count)
                        .append("$")
                        .append(": $")
                        .append(TPL_VAR_TYPES)
                        .append(count)
                        .append("$");
                    String type = PascalExpression.inferType(expr);
                    defaults.put(TPL_VAR_TYPES + count, type);
                    if (expr instanceof PasBaseReferenceExpr) {
                        PasFullyQualifiedIdent ident = ((PasBaseReferenceExpr) expr).getFullyQualifiedIdent();
                        defaults.put(TPL_VAR_ARGS + count, ident.getNamePart());
                    }
                    else if (StringUtil.isNotEmpty(type)) {
                        if (type.startsWith("T")) {
                            defaults.put(TPL_VAR_ARGS + count, type.substring(1));
                        }
                        else {
                            defaults.put(TPL_VAR_ARGS + count, type.substring(0, 1).toLowerCase() + (count + 1));
                        }
                    }
                    count++;
                }
            }
            return Pair.create(params.length() != 0 ? params.toString() : "$" + TPL_VAR_PARAMS + "$", defaults);
        }

        @Override
        public void afterExecution(Editor editor, PsiFile file, TemplateState state) {
            if ((null == editor.getProject()) || fixActionDataArray.isEmpty()) {
                return;
            }
            FixActionData data = fixActionDataArray.iterator().next();
            try {
                if (data.parent != null) {
                    PsiElement routine = PsiUtil.findElementAt(data.parent, data.offset - data.parent.getTextRange().getStartOffset());
                    if (!(routine instanceof PascalRoutine)) {
                        routine = routine != null ? routine.getParent() : null;
                    }
                    if (scope instanceof PascalStructType) {
                        if (!(scope instanceof PasInterfaceTypeDecl) && null == callScope) {                // Scope specified as FQN part
                            if (routine instanceof PascalRoutine) {
                                PascalRoutineActions.ActionImplement act = new PascalRoutineActions.ActionImplement(
                                    ObjectPascalLocalize.actionImplement(),
                                    (PascalNamedElement) routine
                                );
                                act.applyFix(
                                    editor.getProject(),
                                    IntentionContext.of(editor.getProject(), editor, routine.getContainingFile()).createDescriptor(act)
                                );
                            }
                        }
                        else {                                                                            // Called within method
                            if (routine instanceof PascalRoutine) {
                                PascalRoutineActions.ActionDeclare act = new PascalRoutineActions.ActionDeclare(
                                    ObjectPascalLocalize.actionDeclareRoutine(),
                                    (PascalNamedElement) routine
                                );
                                act.applyFix(
                                    editor.getProject(),
                                    IntentionContext.of(editor.getProject(), editor, routine.getContainingFile()).createDescriptor(act)
                                );
                            }
                        }
                    }
                }
            }
            catch (ProcessCanceledException e) {
                throw e;
            }
            catch (Exception e) {
                LOG.info("Error in PascalActionDeclare.afterExecution()", e);
            }
        }
    }

    public static class ActionCreateRoutineHP extends ActionCreateRoutine implements HighPriorityAction {
        ActionCreateRoutineHP(
            @Nonnull LocalizeValue name,
            PascalNamedElement element,
            PsiElement scope,
            PsiElement callScope,
            PasClassPropertySpecifier spec
        ) {
            super(name, element, scope, callScope, spec);
        }
    }

    public static LocalQuickFix newActionCreateRoutine(
        @Nonnull LocalizeValue message,
        PascalNamedElement namedElement,
        PsiElement scope,
        PsiElement callScope,
        boolean priority,
        PasClassPropertySpecifier spec
    ) {
        if (priority) {
            return new PascalActionDeclare.ActionCreateRoutineHP(message, namedElement, scope, callScope, spec);
        }
        else {
            return new PascalActionDeclare.ActionCreateRoutine(message, namedElement, scope, callScope, spec);
        }
    }

    private static final String PLACEHOLDER_DATA = "---";

    @SuppressWarnings("unchecked")
    // Fills data parent and offset and returns True if section for new member already exists
    private static boolean fillParent(
        PsiElement file,
        FixActionData data,
        Class<? extends PsiElement> sectionClass,
        Class<? extends PsiElement> sectionItemClass
    ) {
        PsiElement section = PsiUtil.getNearestAffectingDeclarationsRoot(data.element);
        data.text = PLACEHOLDER_DATA + "\n";
        for (int i = 0; i < MAX_SECTION_LEVELS; i++) {
            section = section != null ? section : file;
            data.parent = PsiUtil.findInSameSection(section, sectionClass);
            if (!canAffect(data.parent, data.element)) {
                data.parent = PsiUtil.findInSameSection(
                    section,
                    PasImplDeclSection.class,
                    PasBlockGlobal.class,
                    PasBlockLocal.class,
                    PasUnitInterface.class
                );
                if (canAffect(data.parent, data.element)) {
                    data.offset = data.parent.getTextOffset();
                    PasUnitInterface intf =
                        PsiTreeUtil.findChildOfType(data.parent, PasUnitInterface.class, false);    // Move after "INTERFACE"
                    ASTNode pos = intf != null ? TreeUtil.skipElements(
                        intf.getNode().getFirstChildNode(),
                        TokenSet.create(PasTypes.INTERFACE)
                    ) : null;
                    if (pos != null) {
                        data.offset = intf.getUsesClause() != null
                            ? intf.getUsesClause().getTextRange().getEndOffset()
                            : pos.getTextRange().getStartOffset();
                        data.text = "\n" + data.text;
                    }
                    return false;
                }
            }
            else {                                                                                  // section found and can affect target
                data.offset = data.parent.getTextRange().getEndOffset();
                data.text = "\n" + PLACEHOLDER_DATA;
                if ((sectionItemClass != null) && (PsiTreeUtil.getParentOfType(data.element, sectionClass) == data.parent)) {
                    PsiElement sectionItem = PsiTreeUtil.getParentOfType(data.element, sectionItemClass);
                    if (sectionItem != null) {
                        TextRange commentRange =
                            PascalDocumentationProvider.findElementCommentRange(sectionItem.getContainingFile(), sectionItem);
                        data.text = data.text + "\n";
                        data.offset = commentRange != TextRange.EMPTY_RANGE
                            ? commentRange.getStartOffset()
                            : sectionItem.getTextRange().getStartOffset();
                    }
                }
                return true;
            }
            section = PsiUtil.getNearestAffectingDeclarationsRoot(section);
            if (i == MAX_SECTION_LEVELS - 1) {
                throw new RuntimeException("Error finding section");
            }
        }
        data.parent = null;
        return false;
    }

    private static boolean canAffect(PsiElement parent, PsiElement element) {
        return (parent != null) && (parent.getTextOffset() <= element.getTextOffset());
    }

    /**
     * @author George Bakhtadze
     * @since 2015-03-24
     */
    static final class FixActionData implements Comparable<FixActionData> {
        final PsiElement element;
        final String name;
        // The parent will be formatted
        PsiElement parent;
        String text = null;
        int offset = 0;
        DataType dataType = DataType.TEXT;
        Map<String, String> variableDefaults;

        FixActionData(PascalNamedElement element) {
            this.element = element;
            this.name = element.getName();
        }

        FixActionData(PsiElement element, String entityName) {
            this.element = element;
            this.name = entityName;
        }

        FixActionData(FixActionData data) {
            this.element = data.element;
            this.name = data.name;
        }

        @Override
        public int compareTo(@Nonnull FixActionData data) {
            return data.offset - offset;
        }

        void createTemplate(String text, Map<String, String> variableDefaults) {
            assert dataType != DataType.COMPLEX_TEMPLATE;
            this.variableDefaults = variableDefaults;
            dataType = DataType.TEMPLATE;
            this.text = text;
        }

        private enum DataType {
            // the action data will insert some text
            TEXT,
            // the action data will use template engine
            TEMPLATE,
            // all data of an action will form a complex inline template (parent fields should be the same)
            COMPLEX_TEMPLATE
        }
    }

}
