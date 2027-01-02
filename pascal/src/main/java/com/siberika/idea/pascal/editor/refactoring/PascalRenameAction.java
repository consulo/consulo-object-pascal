package com.siberika.idea.pascal.editor.refactoring;

import consulo.language.editor.inspection.LocalQuickFix;
import consulo.language.editor.inspection.ProblemDescriptor;
import consulo.language.editor.refactoring.RefactoringFactory;
import consulo.language.psi.PsiElement;
import consulo.localize.LocalizeValue;
import consulo.project.Project;
import jakarta.annotation.Nonnull;

/**
 * @author George Bakhtadze
 * @since 2018-04-27
 */
public class PascalRenameAction implements LocalQuickFix {
    private final PsiElement element;
    private final String newName;
    @Nonnull
    private final LocalizeValue myName;

    public PascalRenameAction(PsiElement element, String newName, @Nonnull LocalizeValue name) {
        super();
        this.element = element;
        this.newName = newName;
        this.myName = name;
    }

    @Nonnull
    @Override
    public LocalizeValue getName() {
        return myName;
    }

    @Override
    public boolean startInWriteAction() {
        return false;
    }

    @Override
    public void applyFix(Project project, ProblemDescriptor descriptor) {
        RefactoringFactory.getInstance(project).createRename(element, newName, false, false).run();
    }
}
