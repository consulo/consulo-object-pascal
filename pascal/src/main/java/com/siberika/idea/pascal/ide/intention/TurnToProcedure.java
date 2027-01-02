package com.siberika.idea.pascal.ide.intention;

import com.siberika.idea.pascal.PascalFileType;
import com.siberika.idea.pascal.PascalLanguage;
import com.siberika.idea.pascal.lang.psi.PascalRoutine;
import consulo.annotation.access.RequiredReadAction;
import consulo.codeEditor.Editor;
import consulo.language.Language;
import consulo.language.editor.intention.IntentionContext;
import consulo.language.editor.intention.IntentionExample;
import consulo.language.psi.PsiElement;
import consulo.localize.LocalizeValue;
import consulo.object.pascal.localize.ObjectPascalLocalize;
import consulo.project.Project;
import jakarta.annotation.Nonnull;
import org.jspecify.annotations.Nullable;

import java.util.List;

class TurnToProcedure extends RoutineIntention {
    @Override
    public String getId() {
        return "pascal.TurnToProcedure";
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
        return ObjectPascalLocalize.intentionTurnToProcedureDescription();
    }

    @Override
    public List<IntentionExample> getExamples() {
        return List.of(new IntentionExample(
            PascalFileType.INSTANCE,
            ObjectPascalLocalize.intentionTurnToProcedureBefore(),
            ObjectPascalLocalize.intentionTurnToProcedureAfter()
        ));
    }

    @Nonnull
    @Override
    public LocalizeValue getName() {
        return ObjectPascalLocalize.actionFixRoutineToProcedure();
    }

    @Override
    @RequiredReadAction
    protected @Nullable LocalizeValue getFixName(IntentionContext context, PsiElement element) {
        Editor editor = context.editor();
        PascalRoutine routine = getRoutineHeader(editor, element);
        return (routine != null) && routine.isFunction() ? getName() : null;
    }

    @Override
    protected void applyFix(IntentionContext context, PsiElement element) {
        Project project = context.project();
        Editor editor = context.editor();
        PascalRoutine routine = getRoutineHeader(editor, element);
        if ((null != routine) && routine.isFunction()) {
            PascalRoutine target = getTargetRoutine(editor, element);
            changeToProcedure(project, routine);
            if (target != null && target.isFunction()) {
                changeToProcedure(project, target);
            }
        }
    }
}
