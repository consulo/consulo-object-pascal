package com.siberika.idea.pascal.ide.intention;

import com.siberika.idea.pascal.PascalFileType;
import com.siberika.idea.pascal.PascalLanguage;
import com.siberika.idea.pascal.lang.psi.PasCompoundStatement;
import com.siberika.idea.pascal.lang.psi.PasStatement;
import com.siberika.idea.pascal.lang.psi.impl.PasElementFactory;
import com.siberika.idea.pascal.util.PsiUtil;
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
import consulo.project.Project;
import jakarta.annotation.Nonnull;
import org.jspecify.annotations.Nullable;

import java.util.List;

class AddCompoundStatement extends ElementIntentionTool {
    @Override
    public String getId() {
        return "pascal.AddCompoundStatement";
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
        return ObjectPascalLocalize.intentionAddCompoundStatementDescription();
    }

    @Override
    public List<IntentionExample> getExamples() {
        return List.of(new IntentionExample(
            PascalFileType.INSTANCE,
            ObjectPascalLocalize.intentionAddCompoundStatementBefore(),
            ObjectPascalLocalize.intentionAddCompoundStatementAfter()
        ));
    }

    @Nonnull
    @Override
    public LocalizeValue getName() {
        return ObjectPascalLocalize.actionFixStatementAddCompound();
    }

    @Override
    @RequiredReadAction
    protected @Nullable LocalizeValue getFixName(IntentionContext context, PsiElement element) {
        PsiElement parent = StmtUtil.getStatement(element);
        if (StmtUtil.isStructuredOperatorStatement(parent)) {
            PasStatement stmt = PsiTreeUtil.getChildOfType(parent, PasStatement.class);
            return (stmt != null) && (stmt.getCompoundStatement() == null) ? getName() : null;
        } else {
            return null;
        }
    }

    @Override
    protected void applyFix(IntentionContext context, PsiElement element) {
        Project project = context.project();
        PsiElement parent = StmtUtil.getStatement(element);
        PasStatement stmt = StmtUtil.isStructuredOperatorStatement(parent) ? PsiTreeUtil.getChildOfType(parent, PasStatement.class) : null;
        if (PsiUtil.isElementUsable(stmt)) {
            PasCompoundStatement compoundStatement = PasElementFactory.createElementFromText(project, "begin end", PasCompoundStatement.class);
            if (compoundStatement != null) {
                List<PasStatement> stmts = compoundStatement.getStatementList();
                if (!stmts.isEmpty()) {
                    PsiElement oldStmt = stmt.copy();
                    stmts.get(0).replace(oldStmt);
                    stmt.replace(compoundStatement);
                }
            }
        }
    }
}
