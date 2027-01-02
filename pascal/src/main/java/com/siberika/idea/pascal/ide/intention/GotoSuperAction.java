package com.siberika.idea.pascal.ide.intention;

import com.siberika.idea.pascal.PascalLanguage;
import com.siberika.idea.pascal.lang.psi.PasEntityScope;
import com.siberika.idea.pascal.lang.search.GotoSuper;
import com.siberika.idea.pascal.util.EditorUtil;
import consulo.annotation.access.RequiredReadAction;
import consulo.codeEditor.Editor;
import consulo.language.Language;
import consulo.language.editor.intention.IntentionContext;
import consulo.language.psi.PsiElement;
import consulo.localize.LocalizeValue;
import consulo.object.pascal.localize.ObjectPascalLocalize;
import jakarta.annotation.Nonnull;
import org.jspecify.annotations.Nullable;

import java.util.Collection;

class GotoSuperAction extends NavIntentionActionBase  {
    @Override
    public String getId() {
        return "pascal.GotoSuperAction";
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
        return ObjectPascalLocalize.intentionGotoSuperDescription();
    }

    @Nonnull
    @Override
    public LocalizeValue getName() {
        return ObjectPascalLocalize.actionFixStructGotoSuper();
    }

    @Override
    @RequiredReadAction
    protected @Nullable LocalizeValue getFixName(IntentionContext context, PsiElement element) {
        return GotoSuper.hasSuperTargets(element) ? getName() : null;
    }

    @Override
    protected void applyFix(IntentionContext context, PsiElement element) {
        Editor editor = context.editor();
        Collection<PasEntityScope> targets = GotoSuper.search(element).findAll();
        EditorUtil.navigateTo(editor, getName(), targets);
    }
}
