/*
 * Copyright 2013-2026 consulo.io
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 * http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package com.siberika.idea.pascal.editor.settings;

import com.siberika.idea.pascal.PascalFileType;
import com.siberika.idea.pascal.PascalLanguage;
import consulo.annotation.component.ExtensionImpl;
import consulo.language.Language;
import consulo.language.codeStyle.property.CodeStyleDescription;
import consulo.language.codeStyle.property.CodeStylePage;
import consulo.language.codeStyle.property.LanguageCodeStyleProvider;
import consulo.language.codeStyle.property.StandardCodeStyle;
import consulo.language.codeStyle.property.StandardCodeStylePages;
import consulo.language.codeStyle.property.StandardIndents;
import consulo.object.pascal.localize.ObjectPascalLocalize;

/**
 * @author VISTALL
 * @since 2026-12-28
 */
@ExtensionImpl
public class PascalCodeStyleProvider implements LanguageCodeStyleProvider {
    @Override
    public Language getLanguage() {
        return PascalLanguage.INSTANCE;
    }

    @Override
    public void describe(CodeStyleDescription description) {
        description.group(PascalCodeStyle.GROUP);
        description.defaults()
            .set(StandardCodeStyle.INDENT_SIZE, 2)
            .set(StandardCodeStyle.CONTINUATION_INDENT_SIZE, 4)
            .set(StandardCodeStyle.TAB_SIZE, 2);

        description.indents(StandardIndents.SMART).add(PascalCodeStyle.INDENT_BEGIN_END);
        description.page(StandardCodeStylePages.INDENTS).sample(ObjectPascalLocalize.codestyleSample(), PascalFileType.INSTANCE);

        describeSpaces(description.page(StandardCodeStylePages.SPACES));
        describeBlankLines(description.page(StandardCodeStylePages.BLANK_LINES));
        describeWrapping(description.page(StandardCodeStylePages.WRAPPING));
    }

    private static void describeSpaces(CodeStylePage page) {
        page.sample(ObjectPascalLocalize.codestyleSample(), PascalFileType.INSTANCE);

        page.section(StandardCodeStyle.SPACE_AROUND_ASSIGNMENT_OPERATORS.getSection())
            .add(StandardCodeStyle.SPACE_AROUND_ASSIGNMENT_OPERATORS, ObjectPascalLocalize.styleSettingsSpacesAroundAssignment())
            .add(StandardCodeStyle.SPACE_AROUND_LOGICAL_OPERATORS, ObjectPascalLocalize.styleSettingsSpacesAroundOperations())
            .add(PascalCodeStyle.SPACE_AROUND_EQ_DECL)
            .add(PascalCodeStyle.SPACE_AROUND_RANGE);
        page.section(StandardCodeStyle.SPACE_WITHIN_PARENTHESES.getSection())
            .add(StandardCodeStyle.SPACE_WITHIN_BRACKETS)
            .add(StandardCodeStyle.SPACE_WITHIN_PARENTHESES)
            .add(StandardCodeStyle.SPACE_WITHIN_METHOD_PARENTHESES, ObjectPascalLocalize.styleSettingsSpacesWithinRoutineDeclParen())
            .add(StandardCodeStyle.SPACE_WITHIN_METHOD_CALL_PARENTHESES, ObjectPascalLocalize.styleSettingsSpacesWithinRoutineCallParen());
        // Pascal has no ternary operator, the colon is the one before a type
        page.section(ObjectPascalLocalize.styleSettingsSpacesGroupDeclarations())
            .add(StandardCodeStyle.SPACE_BEFORE_COLON)
            .add(StandardCodeStyle.SPACE_AFTER_COLON);
        page.add(
            StandardCodeStyle.SPACE_AFTER_COMMA_IN_TYPE_ARGUMENTS,
            StandardCodeStyle.SPACE_BEFORE_COMMA,
            StandardCodeStyle.SPACE_AFTER_COMMA,
            StandardCodeStyle.SPACE_BEFORE_SEMICOLON,
            StandardCodeStyle.SPACE_AFTER_SEMICOLON
        );
    }

    private static void describeBlankLines(CodeStylePage page) {
        page.sample(ObjectPascalLocalize.codestyleSample(), PascalFileType.INSTANCE);

        page.section(StandardCodeStyle.KEEP_BLANK_LINES_IN_CODE.getSection())
            .add(StandardCodeStyle.KEEP_BLANK_LINES_IN_DECLARATIONS)
            .add(StandardCodeStyle.KEEP_BLANK_LINES_IN_CODE)
            .add(StandardCodeStyle.KEEP_BLANK_LINES_BEFORE_RBRACE, ObjectPascalLocalize.styleSettingsBlanklinesBeforeEnd());
        page.section(StandardCodeStyle.BLANK_LINES_AFTER_PACKAGE.getSection())
            .add(StandardCodeStyle.BLANK_LINES_AFTER_PACKAGE, ObjectPascalLocalize.styleSettingsBlanklinesAfterModulehead())
            .add(StandardCodeStyle.BLANK_LINES_BEFORE_IMPORTS, ObjectPascalLocalize.styleSettingsBlanklinesBeforeUses())
            .add(StandardCodeStyle.BLANK_LINES_AFTER_IMPORTS, ObjectPascalLocalize.styleSettingsBlanklinesAfterUses())
            .add(StandardCodeStyle.BLANK_LINES_AROUND_CLASS)
            .add(StandardCodeStyle.BLANK_LINES_AROUND_FIELD)
            .add(
                StandardCodeStyle.BLANK_LINES_AROUND_METHOD_IN_INTERFACE,
                ObjectPascalLocalize.styleSettingsBlanklinesAroundRoutineDeclaration()
            )
            .add(StandardCodeStyle.BLANK_LINES_AROUND_METHOD, ObjectPascalLocalize.styleSettingsBlanklinesAroundRoutineDefinition());
    }

    private static void describeWrapping(CodeStylePage page) {
        page.sample(ObjectPascalLocalize.codestyleWrapping(), PascalFileType.INSTANCE)
            .add(
                StandardCodeStyle.RIGHT_MARGIN,
                StandardCodeStyle.WRAP_ON_TYPING,
                PascalCodeStyle.BEGIN_ON_NEW_LINE,
                StandardCodeStyle.WRAP_LONG_LINES
            );
        page.section(StandardCodeStyle.KEEP_LINE_BREAKS.getSection())
            .add(StandardCodeStyle.KEEP_LINE_BREAKS)
            .add(StandardCodeStyle.KEEP_MULTIPLE_EXPRESSIONS_IN_ONE_LINE)
            .add(StandardCodeStyle.KEEP_SIMPLE_BLOCKS_IN_ONE_LINE)
            .add(StandardCodeStyle.KEEP_SIMPLE_METHODS_IN_ONE_LINE, ObjectPascalLocalize.styleSettingsWrapKeepSimpleRoutines())
            .add(PascalCodeStyle.KEEP_SIMPLE_SECTIONS_IN_ONE_LINE);
        page.add(StandardCodeStyle.ELSE_ON_NEW_LINE);
    }
}
