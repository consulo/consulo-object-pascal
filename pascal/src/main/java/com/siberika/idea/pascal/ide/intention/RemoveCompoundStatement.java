package com.siberika.idea.pascal.ide.intention;

import com.siberika.idea.pascal.PascalFileType;
import com.siberika.idea.pascal.PascalLanguage;
import com.siberika.idea.pascal.lang.psi.PasCompoundStatement;
import com.siberika.idea.pascal.lang.psi.PasStatement;
import com.siberika.idea.pascal.lang.psi.PasStmtEmpty;
import com.siberika.idea.pascal.util.StmtUtil;
import consulo.annotation.access.RequiredReadAction;
import consulo.language.Language;
import consulo.language.editor.intention.ElementIntentionTool;
import consulo.language.editor.intention.IntentionContext;
import consulo.language.editor.intention.IntentionExample;
import consulo.language.psi.PsiElement;
import consulo.language.psi.util.PsiTreeUtil;
import consulo.localize.LocalizeValue;
import consulo.object.pascal.localize.ObjectPascalLocalize;
import jakarta.annotation.Nonnull;
import org.jspecify.annotations.Nullable;

import java.util.List;

class RemoveCompoundStatement extends ElementIntentionTool {
    @Override
    public String getId() {
        return "pascal.RemoveCompoundStatement";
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
        return ObjectPascalLocalize.intentionRemoveCompoundStatementDescription();
    }

    @Override
    public List<IntentionExample> getExamples() {
        return List.of(new IntentionExample(
            PascalFileType.INSTANCE,
            ObjectPascalLocalize.intentionRemoveCompoundStatementBefore(),
            ObjectPascalLocalize.intentionRemoveCompoundStatementAfter()
        ));
    }

    @Nonnull
    @Override
    public LocalizeValue getName() {
        return ObjectPascalLocalize.actionFixStatementRemoveCompound();
    }

    @Override
    @RequiredReadAction
    protected @Nullable LocalizeValue getFixName(IntentionContext context, PsiElement element) {
        PsiElement parent = StmtUtil.getStatement(element);
        if (StmtUtil.isStructuredOperatorStatement(parent)) {
            PasStatement stmt = PsiTreeUtil.getChildOfType(parent, PasStatement.class);
            if (stmt != null) {
                PasCompoundStatement compoundStatement = stmt.getCompoundStatement();
                return (compoundStatement != null) && isSingleOrEmptyCompoundStatement(compoundStatement) ? getName() : null;
            }
            else {
                return null;
            }
        }
        else {
            return null;
        }
    }

    @Override
    protected void applyFix(IntentionContext context, PsiElement element) {
        PsiElement parent = StmtUtil.getStatement(element);
        PasStatement stmt = StmtUtil.isStructuredOperatorStatement(parent) ? PsiTreeUtil.getChildOfType(parent, PasStatement.class) : null;
        PasCompoundStatement compoundStatement = stmt != null ? stmt.getCompoundStatement() : null;
        PasStatement statement;
        if ((compoundStatement != null) && isSingleOrEmptyCompoundStatement(compoundStatement)) {
            statement = !compoundStatement.getStatementList().isEmpty() ? compoundStatement.getStatementList().get(0) : null;
            if (statement != null) {
                compoundStatement.replace(statement);
            }
            else {
                compoundStatement.delete();
            }
        }
    }

    private static boolean isSingleOrEmptyCompoundStatement(PasCompoundStatement statement) {
        List<PasStatement> list = statement.getStatementList();
        return (list.size() < 2) || ((list.size() == 2) && (list.get(1).getFirstChild() instanceof PasStmtEmpty));
    }
}
