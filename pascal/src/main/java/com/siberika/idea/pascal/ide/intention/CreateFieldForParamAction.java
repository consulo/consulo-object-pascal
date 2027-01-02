package com.siberika.idea.pascal.ide.intention;

import com.siberika.idea.pascal.PascalFileType;
import com.siberika.idea.pascal.PascalLanguage;
import com.siberika.idea.pascal.editor.PascalActionDeclare;
import com.siberika.idea.pascal.ide.actions.SectionToggle;
import com.siberika.idea.pascal.ide.actions.quickfix.IdentQuickFixes;
import com.siberika.idea.pascal.lang.context.ContextUtil;
import com.siberika.idea.pascal.lang.psi.*;
import com.siberika.idea.pascal.lang.psi.impl.PasField;
import com.siberika.idea.pascal.lang.psi.impl.RoutineUtil;
import com.siberika.idea.pascal.util.PsiUtil;
import consulo.annotation.access.RequiredReadAction;
import consulo.application.ApplicationManager;
import consulo.application.util.query.Query;
import consulo.codeEditor.Editor;
import consulo.language.Language;
import consulo.language.editor.intention.ElementIntentionTool;
import consulo.language.editor.intention.IntentionContext;
import consulo.language.editor.intention.IntentionExample;
import consulo.language.editor.template.TemplateState;
import consulo.language.psi.PsiElement;
import consulo.language.psi.PsiFile;
import consulo.language.psi.PsiReference;
import consulo.language.psi.scope.LocalSearchScope;
import consulo.language.psi.search.ReferencesSearch;
import consulo.localize.LocalizeValue;
import consulo.object.pascal.localize.ObjectPascalLocalize;
import consulo.project.Project;
import consulo.util.lang.StringUtil;
import jakarta.annotation.Nonnull;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

class CreateFieldForParamAction extends ElementIntentionTool {
    @Override
    public String getId() {
        return "pascal.CreateFieldForParamAction";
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
        return ObjectPascalLocalize.intentionCreateFieldForParamDescription();
    }

    @Override
    public List<IntentionExample> getExamples() {
        return List.of(new IntentionExample(
            PascalFileType.INSTANCE,
            ObjectPascalLocalize.intentionCreateFieldForParamBefore(),
            ObjectPascalLocalize.intentionCreateFieldForParamAfter()
        ));
    }

    @Override
    public LocalizeValue getName() {
        return ObjectPascalLocalize.actionFixCreateField("");
    }

    protected LocalizeValue getFixName(PascalNamedElement parameter) {
        return ObjectPascalLocalize.actionFixCreateField(parameter.getName());
    }

    @Override
    @RequiredReadAction
    protected @Nullable LocalizeValue getFixName(IntentionContext context, PsiElement element) {
        if (!PsiUtil.isElementUsable(element)) {
            return null;
        }
        if (element.getNode().getElementType() == PasTypes.NAME) {
            element = element.getParent();
        }
        if (element instanceof PasNamedIdent && element.getParent() instanceof PasFormalParameter) {
            PascalNamedElement namedElement = (PascalNamedElement) element;
            PascalRoutine routine = getRoutine(namedElement);
            if (routine != null) {
                PasEntityScope scope = routine.getContainingScope();
                return (scope instanceof PascalStructType) && (scope.getField(getFieldName(namedElement.getName())) == null) ? getFixName(namedElement) : null;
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
        Project project = context.project();
        Editor editor = context.editor();
        PsiElement parameter = element.getNode().getElementType() == PasTypes.NAME ? element.getParent() : element;
        if (!(parameter instanceof PasNamedIdent) || !(parameter.getParent() instanceof PasFormalParameter)) {
            return;
        }
        PascalNamedElement namedElement = (PascalNamedElement) parameter;
        PascalRoutine routine = getRoutine(namedElement);
        if (routine != null) {
            PasEntityScope classScope = routine.getContainingScope();
            if (classScope instanceof PascalStructType) {
                String fieldName = getFieldName(namedElement.getName());
                PascalActionDeclare.ActionCreateField cfa = new PascalActionDeclare.ActionCreateField(
                    getFixName(namedElement),
                    RoutineUtil.getParameterType(namedElement),
                    namedElement,
                    classScope
                ) {
                    public void afterExecution(Editor editor, PsiFile file, TemplateState state) {
                        addParamAssignment(classScope, routine, namedElement, fieldName);
                    }
                };
                cfa.applyFix(project, IntentionContext.of(project, editor, routine.getContainingFile()).createDescriptor(cfa));
            }
        }
    }

    static String getFieldName(String name) {
        return "F" + getPropertyName(name);
    }

    static PascalRoutine getRoutine(PascalNamedElement element) {
        if (PsiUtil.isFormalParameterName(element) && (element.getParent().getParent() instanceof PasFormalParameterSection)
            && (element.getParent().getParent().getParent() instanceof PascalRoutine)) {
            return (PascalRoutine) element.getParent().getParent().getParent();
        }
        return null;
    }

    @RequiredReadAction
    static void addParamAssignment(PasEntityScope classScope, PascalRoutine routine, PascalNamedElement namedElement, String fieldName) {
        if (routine instanceof PascalExportedRoutine) {
            PsiElement element = SectionToggle.retrieveImplementation(routine, true);
            routine = element instanceof PasRoutineImplDecl ? (PascalRoutine) element : null;
        }
        if (routine instanceof PasRoutineImplDecl) {
            PasField fieldAdded = classScope.getField(fieldName);
            PascalNamedElement assignment = fieldAdded != null ? getAssignment(fieldAdded.getElement()) : null;
            if (assignment != null) {             // assignment already exists
                return;
            }
            boolean after = true;
            PsiElement anchor = null;
            for (String parameterName : routine.getFormalParameterNames()) {
                if (namedElement.getName().equalsIgnoreCase(parameterName)) {
                    if (anchor != null) {
                        break;
                    }
                    after = false;
                }
                else {
                    PasField paramField = classScope.getField(getFieldName(parameterName));
                    PsiElement newAnchor = paramField != null ? getAssignment(paramField.getElement()) : null;
                    if (newAnchor != null) {
                        anchor = PsiUtil.skipToExpressionParent(newAnchor);  // should be immediate child of routine statement block
                        anchor = ((anchor != null) && after) ? anchor.getNextSibling() : anchor;
                        if (!after) {
                            break;
                        }
                    }
                }
            }

            PsiElement parent = getRoutineStmtBlock(routine);
            if (null == anchor) {
                after = true;
                anchor = parent != null ? parent.getFirstChild() : null;
            }
            if ((parent != null) && (anchor != null)) {
                PsiElement anchorFinal = anchor;
                boolean afterFinal = after;
                ApplicationManager.getApplication().runWriteAction(
                    () -> IdentQuickFixes.addElements(parent, anchorFinal, afterFinal, fieldName, ":=", namedElement.getName(), ";")
                );
            }
        }
    }

    private static String getPropertyName(String name) {
        return StringUtil.capitalize(name);
    }

    @RequiredReadAction
    private static PascalNamedElement getAssignment(PascalNamedElement element) {
        Query<PsiReference> usages = ReferencesSearch.search(element, new LocalSearchScope(element.getContainingFile()));
        AtomicReference<PascalNamedElement> result = new AtomicReference<>();
        usages.forEach(psiReference -> {
            if (psiReference.getElement() instanceof PascalNamedElement namedElem && ContextUtil.isAssignLeftPart(namedElem)) {
                result.set(namedElem);
                return false;
            }
            return true;
        });
        return result.get();
    }

    private static PsiElement getRoutineStmtBlock(PascalRoutine routine) {
        PasRoutineImplDecl routineImpl = (PasRoutineImplDecl) routine;
        PasProcBodyBlock body = routineImpl.getProcBodyBlock();
        PasBlockLocal block = body != null ? body.getBlockLocal() : null;
        PasBlockBody blockBody = block != null ? block.getBlockBody() : null;
        return blockBody != null ? blockBody.getCompoundStatement() : null;
    }
}
