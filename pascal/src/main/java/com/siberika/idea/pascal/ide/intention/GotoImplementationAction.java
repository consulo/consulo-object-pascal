package com.siberika.idea.pascal.ide.intention;

import com.siberika.idea.pascal.PascalLanguage;
import com.siberika.idea.pascal.lang.psi.*;
import com.siberika.idea.pascal.lang.search.DescendingEntities;
import com.siberika.idea.pascal.util.EditorUtil;
import com.siberika.idea.pascal.util.PsiUtil;
import consulo.annotation.access.RequiredReadAction;
import consulo.codeEditor.Editor;
import consulo.language.Language;
import consulo.language.editor.intention.IntentionContext;
import consulo.language.psi.PsiElement;
import consulo.language.psi.PsiErrorElement;
import consulo.language.psi.PsiUtilCore;
import consulo.language.psi.PsiWhiteSpace;
import consulo.language.psi.scope.GlobalSearchScope;
import consulo.language.psi.util.PsiTreeUtil;
import consulo.localize.LocalizeValue;
import consulo.object.pascal.localize.ObjectPascalLocalize;
import jakarta.annotation.Nonnull;
import org.jspecify.annotations.Nullable;

import java.util.Collection;

class GotoImplementationAction extends NavIntentionActionBase {
    @Override
    public String getId() {
        return "pascal.GotoImplementationAction";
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
        return ObjectPascalLocalize.intentionGotoImplementationDescription();
    }

    @Nonnull
    @Override
    public LocalizeValue getName() {
        return ObjectPascalLocalize.actionFixStructGotoDescending();
    }

    @Override
    @RequiredReadAction
    protected @Nullable LocalizeValue getFixName(IntentionContext context, PsiElement element) {
        return getScopeElement(element) != null ? getName() : null;
    }

    @Override
    protected void applyFix(IntentionContext context, PsiElement element) {
        Editor editor = context.editor();
        PasEntityScope scope = getScopeElement(element);
        Collection<PsiElement> targets =
            DescendingEntities.getQuery(scope, GlobalSearchScope.allScope(PsiUtilCore.getProjectInReadAction(element))).findAll();
        EditorUtil.navigateTo(editor, getName(), targets);
    }

    private static PasEntityScope getScopeElement(PsiElement element) {
        element = PsiTreeUtil.skipParentsOfType(element, PsiWhiteSpace.class, PsiErrorElement.class);
        if ((element instanceof PascalRoutine) || (element instanceof PascalStructType)) {
            return (PasEntityScope) element;
        }
        return ((element instanceof PascalNamedElement) && (element.getParent() instanceof PasGenericTypeIdent))
            ? PsiUtil.getStructByElement(element) : null;
    }
}
