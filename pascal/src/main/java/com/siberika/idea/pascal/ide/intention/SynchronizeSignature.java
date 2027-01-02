package com.siberika.idea.pascal.ide.intention;

import com.siberika.idea.pascal.PascalFileType;
import com.siberika.idea.pascal.PascalLanguage;
import com.siberika.idea.pascal.lang.psi.*;
import com.siberika.idea.pascal.util.PsiUtil;
import consulo.annotation.access.RequiredReadAction;
import consulo.codeEditor.Editor;
import consulo.language.Language;
import consulo.language.editor.intention.IntentionContext;
import consulo.language.editor.intention.IntentionExample;
import consulo.language.psi.PsiElement;
import consulo.localize.LocalizeValue;
import consulo.object.pascal.localize.ObjectPascalLocalize;
import consulo.project.Project;
import consulo.util.lang.Pair;
import jakarta.annotation.Nonnull;
import jakarta.annotation.Nullable;

import java.util.List;

class SynchronizeSignature extends RoutineIntention {
    @Override
    public String getId() {
        return "pascal.SynchronizeSignature";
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
        return ObjectPascalLocalize.intentionSynchronizeSignatureDescription();
    }

    @Override
    public List<IntentionExample> getExamples() {
        return List.of(new IntentionExample(
            PascalFileType.INSTANCE,
            ObjectPascalLocalize.intentionSynchronizeSignatureBefore(),
            ObjectPascalLocalize.intentionSynchronizeSignatureAfter()
        ));
    }

    @Nonnull
    @Override
    public LocalizeValue getName() {
        return ObjectPascalLocalize.actionFixSignatureSynchronize();
    }

    @Override
    @RequiredReadAction
    protected @Nullable LocalizeValue getFixName(IntentionContext context, PsiElement element) {
        Editor editor = context.editor();
        PascalRoutine routine = getRoutineHeader(editor, element);
        PascalRoutine target = getTargetRoutine(editor, element);
        return (routine != null) && (target != null) && !getSignature(routine).equals(getSignature(target)) ? getName() : null;
    }

    @Override
    protected void applyFix(IntentionContext context, PsiElement element) {
        Project project = context.project();
        Editor editor = context.editor();
        PascalRoutine routine = getRoutineHeader(editor, element);
        PascalRoutine target = getTargetRoutine(editor, element);
        if ((null == routine) || (null == target)) {
            return;
        }
        syncFormalParameters(routine, target);
        syncRoutineType(project, routine, target);
    }

    private void syncRoutineType(Project project, PascalRoutine routine, PascalRoutine target) {
        if (routine.isProcedure() && target.isFunction()) {
            changeToProcedure(project, target);
        }
        else if (routine.isFunction()) {
            if (target.isProcedure()) {
                switchKeyword(project, target, PasTypes.PROCEDURE, "function");
            }
            // add return type
            PsiElement anchor = target.getFormalParameterSection();
            anchor = anchor != null ? anchor : getFormalParametersStart(target);
            if (anchor != null) {
                clearReturnType(target);
                copyReturnType(routine, target, anchor);
            }
        }
    }

    private void copyReturnType(PascalRoutine routine, PascalRoutine target, PsiElement anchor) {
        Pair<PsiElement, PsiElement> returnType = findReturnType(routine);
        if (returnType != null) {
            PsiElement el = returnType.first;
            while (el != returnType.second) {
                target.addAfter(el, anchor);
                el = el.getNextSibling();
                anchor = anchor.getNextSibling();
            }
            target.addAfter(el, anchor);
        }
    }

    private void syncFormalParameters(PascalRoutine routine, PascalRoutine target) {
        PasFormalParameterSection params = routine.getFormalParameterSection();
        PasFormalParameterSection targetParams = target.getFormalParameterSection();
        if (null == params) {
            if (targetParams != null) {
                targetParams.delete();
            }
        }
        else {
            if (targetParams != null) {
                targetParams.replace(params);
            }
            else {
                PsiElement anchor = getFormalParametersStart(target);
                if (anchor != null) {
                    target.addAfter(params, anchor);
                }
            }
        }
    }

    private PsiElement getFormalParametersStart(PascalRoutine target) {
        PsiElement anchor = null;
        for (PsiElement child : target.getChildren()) {
            if (PsiUtil.isInstanceOfAny(child, PasNamedIdent.class, PasClassQualifiedIdent.class)) {
                anchor = child;
            }
            if (child instanceof PasConstrainedTypeParam) {
                anchor = child.getNextSibling();                       // closing >
            }
        }
        return anchor;
    }

    private String getSignature(@Nullable PascalRoutine routine) {
        PasFormalParameterSection params = routine != null ? routine.getFormalParameterSection() : null;
        String result = params != null ? params.getText() : "";
        Pair<PsiElement, PsiElement> returnType = findReturnType(routine);
        if ((returnType != null) && (routine != null)) {
            return result + routine.getText().substring(
                returnType.first.getStartOffsetInParent(),
                returnType.second.getStartOffsetInParent() + returnType.second.getTextLength()
            );
        }
        return result;
    }

}
