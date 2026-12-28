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

import consulo.language.codeStyle.localize.CodeStyleLocalize;
import consulo.language.codeStyle.property.CodeStyleProperty;
import consulo.language.codeStyle.property.CodeStylePropertyGroup;
import consulo.object.pascal.localize.ObjectPascalLocalize;

/**
 * The options of the code style only Pascal has.
 *
 * @author VISTALL
 * @since 2026-12-28
 */
public final class PascalCodeStyle {
    public static final CodeStylePropertyGroup GROUP = CodeStylePropertyGroup.create("PascalCodeStyleSettings");

    public static final CodeStyleProperty<Boolean> INDENT_BEGIN_END = GROUP.bool("INDENT_BEGIN_END")
        .title(ObjectPascalLocalize.styleSettingsIndentBegin_end())
        .build();

    public static final CodeStyleProperty<Boolean> SPACE_AROUND_EQ_DECL = GROUP.bool("SPACE_AROUND_EQ_DECL")
        .title(ObjectPascalLocalize.styleSettingsSpacesAroundDecleq())
        .section(CodeStyleLocalize.groupSpacesAroundOperators())
        .defaultValue(true)
        .build();

    public static final CodeStyleProperty<Boolean> SPACE_AROUND_RANGE = GROUP.bool("SPACE_AROUND_RANGE")
        .title(ObjectPascalLocalize.styleSettingsSpacesAroundRange())
        .section(CodeStyleLocalize.groupSpacesAroundOperators())
        .build();

    public static final CodeStyleProperty<Boolean> BEGIN_ON_NEW_LINE = GROUP.bool("BEGIN_ON_NEW_LINE")
        .title(ObjectPascalLocalize.styleSettingsWrapBeginNewline())
        .section(CodeStyleLocalize.sectionGeneral())
        .defaultValue(true)
        .build();

    public static final CodeStyleProperty<Boolean> KEEP_SIMPLE_SECTIONS_IN_ONE_LINE = GROUP.bool("KEEP_SIMPLE_SECTIONS_IN_ONE_LINE")
        .title(ObjectPascalLocalize.styleSettingsWrapKeepSimpleSections())
        .section(CodeStyleLocalize.wrappingKeepWhenReformatting())
        .build();

    private PascalCodeStyle() {
    }
}
