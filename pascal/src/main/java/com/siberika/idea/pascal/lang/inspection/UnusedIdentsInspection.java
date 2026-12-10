package com.siberika.idea.pascal.lang.inspection;

import com.siberika.idea.pascal.ide.actions.SectionToggle;
import com.siberika.idea.pascal.ide.actions.quickfix.IdentQuickFixes;
import com.siberika.idea.pascal.lang.psi.*;
import com.siberika.idea.pascal.util.PsiUtil;
import consulo.annotation.access.RequiredReadAction;
import consulo.annotation.component.ExtensionImpl;
import consulo.application.util.query.Query;
import consulo.language.editor.inspection.ProblemDescriptor;
import consulo.language.editor.inspection.ProblemHighlightType;
import consulo.language.editor.inspection.ProblemsHolder;
import consulo.language.editor.inspection.scheme.InspectionManager;
import consulo.language.psi.PsiElement;
import consulo.language.psi.PsiManager;
import consulo.language.psi.PsiReference;
import consulo.language.psi.SmartPsiElementPointer;
import consulo.language.psi.resolve.PsiElementProcessor;
import consulo.language.psi.scope.LocalSearchScope;
import consulo.language.psi.search.ReferencesSearch;
import consulo.localize.LocalizeValue;
import consulo.object.pascal.localize.ObjectPascalLocalize;
import consulo.project.Project;
import consulo.util.collection.SmartHashSet;
import jakarta.annotation.Nonnull;

import java.util.List;
import java.util.Set;

import static com.siberika.idea.pascal.PascalBundle.message;

@ExtensionImpl
public class UnusedIdentsInspection extends PascalLocalInspectionBase {
    @Nonnull
    @Override
    public LocalizeValue getDisplayName() {
        return LocalizeValue.localizeTODO("Unused local identifiers detection");
    }

    @Override
    @RequiredReadAction
    public void checkNamedIdent(PascalNamedElement namedIdent, ProblemsHolder holder, boolean isOnTheFly) {
        ProblemDescriptor res =
            annotateIdent(holder.getManager(), namedIdent, isOnTheFly, new LocalSearchScope(namedIdent.getContainingFile()));
        if (res != null) {
            holder.registerProblem(res);
        }
    }

    private ProblemDescriptor annotateIdent(
        InspectionManager holder,
        PascalNamedElement element,
        boolean isOnTheFly,
        LocalSearchScope fileScope
    ) {
        Project project = element.getProject();
        if (element.isLocal()
            && !PsiUtil.isFormalParameterOfExportedRoutineOrProcType(element)
            && !PsiUtil.isPropertyIndexIdent(element)
            && !isImplementedOrOverriddenRoutine(element)) {
            Query<PsiReference> usages = ReferencesSearch.search(element, fileScope);
            final boolean structDecl = PsiUtil.isStructDecl(element);
            final boolean method = PsiUtil.isRoutineName(element);
            if (usages.forEach(psiReference -> {
                PsiElement el = psiReference.getElement();
                return PsiManager.getInstance(project).areElementsEquivalent(element, el)
                    || ((structDecl || method) && el instanceof PasSubIdent
                    && el.getParent() instanceof PasClassQualifiedIdent
                    && el.getParent().getParent() instanceof PasRoutineImplDecl);
            })) {
                return holder.newProblemDescriptor(ObjectPascalLocalize.inspectionWarnUnusedLocalIdent())
                    .range(element)
                    .highlightType(ProblemHighlightType.LIKE_UNUSED_SYMBOL)
                    .showTooltip(true)
                    .onTheFly(isOnTheFly)
                    .withFixes(new IdentQuickFixes.RemoveIdentAction(), new IdentQuickFixes.ExcludeIdentAction())
                    .create();
            }
        }
        return null;
    }

    private boolean isImplementedOrOverriddenRoutine(PascalNamedElement element) {
        if (!((element.getParent() instanceof PasFormalParameter) && (element.getParent().getParent() instanceof PasFormalParameterSection)
            && element.getParent().getParent().getParent() instanceof PasRoutineImplDecl)) {
            return false;
        }
        PascalRoutine routine = (PascalRoutine) element.getParent().getParent().getParent();
        PasEntityScope scope = routine.getContainingScope();
        if (!(scope instanceof PasClassTypeDecl)) {
            return false;
        }
        PasExportedRoutine exportedRoutine;
        if (routine instanceof PasExportedRoutine expRoutine) {
            exportedRoutine = expRoutine;
        }
        else {
            exportedRoutine = (PasExportedRoutine) SectionToggle.retrieveDeclaration(routine, true);
        }
        if (null == exportedRoutine) {
            return false;
        }
        if (exportedRoutine.isOverridden()) {
            return true;
        }
        final String methodName = exportedRoutine.getReducedName();
        return !processParents(
            (PascalStructType) scope,
            entScope -> !(entScope instanceof PascalInterfaceDecl interfaceDecl)
                || interfaceDecl.getRoutine(methodName) == null
        );
    }

    private boolean processParents(PascalStructType scope, PsiElementProcessor<PasEntityScope> processor) {
        return processStruct(new SmartHashSet<>(), scope, processor, 0);
    }

    @RequiredReadAction
    private boolean processStruct(
        Set<PascalStructType> processed,
        @Nonnull PascalStructType struct,
        PsiElementProcessor<PasEntityScope> processor,
        int recursionCounter
    ) {
        processed.add(struct);
        List<SmartPsiElementPointer<PasEntityScope>> parentScope = struct.getParentScope();
        for (SmartPsiElementPointer<PasEntityScope> parentPtr : parentScope) {
            PasEntityScope el = parentPtr.getElement();
            if (el instanceof PascalStructType structType && !processed.contains(el)) {
                processed.add(structType);
                if (!processor.execute(el)) {
                    return false;
                }
                if (!processStruct(processed, structType, processor, recursionCounter + 1)) {
                    return false;
                }
            }
        }
        return true;
    }
}
