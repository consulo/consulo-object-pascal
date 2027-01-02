package com.siberika.idea.pascal.ide.intention;

import com.siberika.idea.pascal.PascalFileType;
import com.siberika.idea.pascal.PascalLanguage;
import com.siberika.idea.pascal.editor.PascalActionDeclare;
import com.siberika.idea.pascal.lang.psi.*;
import com.siberika.idea.pascal.lang.psi.impl.RoutineUtil;
import consulo.codeEditor.Editor;
import consulo.language.Language;
import consulo.language.editor.intention.IntentionContext;
import consulo.language.editor.intention.IntentionExample;
import consulo.language.editor.template.TemplateState;
import consulo.language.psi.PsiElement;
import consulo.language.psi.PsiFile;
import consulo.localize.LocalizeValue;
import consulo.object.pascal.localize.ObjectPascalLocalize;
import consulo.project.Project;
import jakarta.annotation.Nonnull;

import java.util.List;

class CreatePropertyForParamAction extends CreateFieldForParamAction {
    @Override
    public String getId() {
        return "pascal.CreatePropertyForParamAction";
    }

    @Override
    public Language getLanguage() {
        return PascalLanguage.INSTANCE;
    }

    @Override
    public LocalizeValue[] getGroupPath() {
        return new LocalizeValue[0];
    }

    @Override
    public LocalizeValue getDescription() {
        return ObjectPascalLocalize.intentionCreatePropertyForParamDescription();
    }

    @Override
    public List<IntentionExample> getExamples() {
        return List.of(new IntentionExample(
            PascalFileType.INSTANCE,
            ObjectPascalLocalize.intentionCreatePropertyForParamBefore(),
            ObjectPascalLocalize.intentionCreatePropertyForParamAfter()
        ));
    }

    @Override
    public LocalizeValue getName() {
        return ObjectPascalLocalize.actionFixCreateProperty("");
    }

    @Override
    protected LocalizeValue getFixName(PascalNamedElement parameter) {
        return ObjectPascalLocalize.actionFixCreateProperty(parameter.getName());
    }

    @Override
    protected void applyFix(IntentionContext context, PsiElement element) {
        Project project = context.project();
        Editor editor = context.editor();
        PsiElement parameter = element.getNode().getElementType() == PasTypes.NAME ? element.getParent() : element;
        if (!(parameter instanceof PasNamedIdent) || !(parameter.getParent() instanceof PasFormalParameter)) {
            return;
        }
        PascalNamedElement namedElement = (PascalNamedElement) parameter;
        PascalRoutine routine = getRoutine(namedElement);
        if (routine != null) {
            PasEntityScope classScope = routine.getContainingScope();
            if (classScope instanceof PascalStructType) {
                String fieldName = getFieldName(namedElement.getName());
                PascalActionDeclare.ActionCreatePropertyHP cfa = new PascalActionDeclare.ActionCreatePropertyHP(
                    getFixName(namedElement),
                    namedElement,
                    RoutineUtil.getParameterType(namedElement),
                    classScope
                ) {
                    public void afterExecution(Editor editor, PsiFile file, TemplateState state) {
                        addParamAssignment(classScope, routine, namedElement, fieldName);
                    }
                };
                cfa.applyFix(project, IntentionContext.of(project, editor, routine.getContainingFile()).createDescriptor(cfa));
            }
        }
    }

}
