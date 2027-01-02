package de.espend.idea.php.annotation.doctrine.intention;

import com.jetbrains.php.lang.PhpFileType;
import com.jetbrains.php.lang.PhpLanguage;
import com.jetbrains.php.lang.documentation.phpdoc.psi.PhpDocComment;
import com.jetbrains.php.lang.parser.PhpElementTypes;
import com.jetbrains.php.lang.psi.elements.Field;
import com.jetbrains.php.lang.psi.elements.PhpPsiElement;
import consulo.annotation.access.RequiredReadAction;
import consulo.annotation.component.ExtensionImpl;
import consulo.codeEditor.Editor;
import consulo.component.util.Iconable;
import consulo.language.Language;
import consulo.language.ast.ASTNode;
import consulo.language.editor.intention.ElementIntentionTool;
import consulo.language.editor.intention.HighPriorityAction;
import consulo.language.editor.intention.IntentionContext;
import consulo.language.editor.intention.IntentionExample;
import consulo.language.psi.PsiElement;
import consulo.language.psi.PsiFile;
import consulo.language.psi.PsiWhiteSpace;
import consulo.language.psi.util.PsiTreeUtil;
import consulo.localize.LocalizeValue;
import consulo.php.annotation.intention.localize.PhpAnnotationIntentionLocalize;
import consulo.project.Project;
import consulo.ui.image.Image;
import de.espend.idea.php.annotation.doctrine.util.DoctrineUtil;
import de.espend.idea.php.annotation.icon.PhpAnnotationIconGroup;
import de.espend.idea.php.annotation.util.PhpDocUtil;
import org.jspecify.annotations.Nullable;

import java.util.List;

/**
 * Intention: "private $id<carpet>;"
 *
 * @author Daniel Espendiller <daniel@espendiller.net>
 */
@ExtensionImpl
public class DoctrineOrmFieldIntention extends ElementIntentionTool implements Iconable, HighPriorityAction {
    @Override
    public String getId() {
        return "PhpAnnotations.DoctrineOrmFieldIntention";
    }

    @Override
    public Language getLanguage() {
        return PhpLanguage.INSTANCE;
    }

    @Override
    public LocalizeValue[] getGroupPath() {
        return new LocalizeValue[0];
    }

    @Override
    public LocalizeValue getDescription() {
        return PhpAnnotationIntentionLocalize.doctrineOrmFieldDescription();
    }

    @Override
    public List<IntentionExample> getExamples() {
        return List.of(new IntentionExample(
            PhpFileType.INSTANCE,
            PhpAnnotationIntentionLocalize.doctrineOrmFieldBefore(),
            PhpAnnotationIntentionLocalize.doctrineOrmFieldAfter()
        ));
    }

    @Override
    @RequiredReadAction
    protected @Nullable LocalizeValue getFixName(IntentionContext context, PsiElement element) {
        Project project = context.project();
        // was plugin.xml <language>PHP</language>
        if (!element.getLanguage().isKindOf(PhpLanguage.INSTANCE)) {
            return null;
        }

        if (!DoctrineUtil.isDoctrineOrmInVendor(project)) {
            return null;
        }

        Field field = getFieldContext(element);
        return field != null && !DoctrineUtil.isOrmColumnProperty(field) ? getName() : null;
    }

    @Override
    protected void applyFix(IntentionContext context, PsiElement psiElement) {
        Editor editor = context.editor();
        Field field = getFieldContext(psiElement);
        PsiFile containingFile = psiElement.getContainingFile();
        if (field != null && containingFile != null) {
            DoctrineUtil.importOrmUseAliasIfNotExists(field);
            PhpDocUtil.addPropertyOrmDocs(field, editor.getDocument(), containingFile);
        }
    }

    @Override
    public LocalizeValue getName() {
        return PhpAnnotationIntentionLocalize.doctrineOrmFieldName();
    }

    private static @Nullable Field getFieldContext(PsiElement element) {
        if (element instanceof Field field) {
            return field;
        }

        Field context = null;

        // direct field context
        // public $foo;
        PsiElement firstParent = PsiTreeUtil.findFirstParent(element, psiElement -> {
            ASTNode node = psiElement.getNode();
            return node != null && node.getElementType() == PhpElementTypes.CLASS_FIELDS;
        });

        if (firstParent instanceof PhpPsiElement) {
            context = PsiTreeUtil.getChildOfType(firstParent, Field.class);
        }

        // docblock before field
        // /** <caret> /*
        // public $foo;
        if (context == null) {
            PhpDocComment parentOfType = PsiTreeUtil.getParentOfType(element, PhpDocComment.class);
            if (parentOfType != null) {
                PhpPsiElement nextPsiSibling = parentOfType.getNextPsiSibling();
                if (nextPsiSibling != null && nextPsiSibling.getNode().getElementType() == PhpElementTypes.CLASS_FIELDS) {
                    context = PsiTreeUtil.getChildOfType(nextPsiSibling, Field.class);
                }
            }
        }

        // at the end of the line
        // public $foo;<caret>
        if (element instanceof PsiWhiteSpace) {
            PsiElement prevSibling = element.getPrevSibling();
            if (prevSibling != null && prevSibling.getNode().getElementType() == PhpElementTypes.CLASS_FIELDS) {
                context = PsiTreeUtil.getChildOfType(prevSibling, Field.class);
            }
        }

        return context;
    }

    @Override
    public Image getIcon(int flags) {
        return PhpAnnotationIconGroup.doctrine();
    }
}
