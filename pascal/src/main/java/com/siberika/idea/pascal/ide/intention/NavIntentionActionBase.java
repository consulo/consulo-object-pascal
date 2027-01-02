package com.siberika.idea.pascal.ide.intention;

import consulo.language.editor.intention.ElementIntentionTool;

public abstract class NavIntentionActionBase extends ElementIntentionTool {

    @Override
    public boolean startInWriteAction() {
        return false;
    }

}
