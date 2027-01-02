package com.siberika.idea.pascal.ide.intention;

import com.siberika.idea.pascal.PascalFileType;
import com.siberika.idea.pascal.PascalLanguage;
import com.siberika.idea.pascal.lang.psi.PasFormalParameterSection;
import com.siberika.idea.pascal.lang.psi.PasTypes;
import com.siberika.idea.pascal.lang.psi.PascalNamedElement;
import com.siberika.idea.pascal.lang.psi.PascalRoutine;
import com.siberika.idea.pascal.lang.psi.impl.PasElementFactory;
import consulo.annotation.access.RequiredReadAction;
import consulo.codeEditor.Editor;
import consulo.language.Language;
import consulo.language.editor.intention.IntentionContext;
import consulo.language.editor.intention.IntentionExample;
import consulo.language.psi.PsiElement;
import consulo.language.psi.util.PsiTreeUtil;
import consulo.localize.LocalizeValue;
import consulo.object.pascal.localize.ObjectPascalLocalize;
import consulo.project.Project;
import jakarta.annotation.Nonnull;
import org.jspecify.annotations.Nullable;

import java.util.List;

class TurnToFunction extends RoutineIntention {
    @Override
    public String getId() {
        return "pascal.TurnToFunction";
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
        return ObjectPascalLocalize.intentionTurnToFunctionDescription();
    }

    @Override
    public List<IntentionExample> getExamples() {
        return List.of(new IntentionExample(
            PascalFileType.INSTANCE,
            ObjectPascalLocalize.intentionTurnToFunctionBefore(),
            ObjectPascalLocalize.intentionTurnToFunctionAfter()
        ));
    }

    @Nonnull
    @Override
    public LocalizeValue getName() {
        return ObjectPascalLocalize.actionFixRoutineToFunction();
    }

    @Override
    @RequiredReadAction
    protected @Nullable LocalizeValue getFixName(IntentionContext context, PsiElement element) {
        Editor editor = context.editor();
        PascalRoutine routine = getRoutineHeader(editor, element);
        return (routine != null) && !routine.isFunction() ? getName() : null;
    }

    @Override
    protected void applyFix(IntentionContext context, PsiElement element) {
        Project project = context.project();
        Editor editor = context.editor();
        PascalRoutine routine = getRoutineHeader(editor, element);
        if ((null != routine) && !routine.isFunction()) {
            PascalRoutine target = getTargetRoutine(editor, element);
            changeToFunction(project, editor, routine, true);
            if (target != null && !target.isFunction()) {
                changeToFunction(project, editor, target, false);
            }
        }
    }

    private void changeToFunction(Project project, Editor editor, PascalRoutine routine, boolean moveCaret) {
        PasFormalParameterSection params = routine.getFormalParameterSection();
        PsiElement anchor = params != null ? params : PsiTreeUtil.getChildOfType(routine, PascalNamedElement.class);
        if (anchor != null) {
            PsiElement added = routine.addAfter(PasElementFactory.createLeafFromText(project, ":"), anchor);
            if ((added != null) && moveCaret) {
                editor.getCaretModel().moveToOffset(added.getTextOffset() + 1);
            }
        }
        switchKeyword(project, routine, PasTypes.PROCEDURE, "function");
    }

}
