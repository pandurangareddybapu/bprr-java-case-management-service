package com.bprr.casemanagement.notifications.domain;

import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class TemplateRendererTest {

    @Test
    void fillsPlaceholdersAndBlanksUnknownOnes() {
        assertThat(TemplateRenderer.render("Case {{caseNumber}} for {{ who }}{{missing}}.",
                Map.of("caseNumber", "CASE-1", "who", "ann"), false))
                .isEqualTo("Case CASE-1 for ann.");
    }

    @Test
    void escapesValuesButNotTheTemplateInHtml() {
        assertThat(TemplateRenderer.render("<p>{{comment}}</p>", Map.of("comment", "<script>alert('x')</script> & co"), true))
                .isEqualTo("<p>&lt;script&gt;alert(&#39;x&#39;)&lt;/script&gt; &amp; co</p>");
    }

    @Test
    void plainTextIsLeftAsIs() {
        assertThat(TemplateRenderer.render("{{v}}", Map.of("v", "<b>$1 \\ ok</b>"), false)).isEqualTo("<b>$1 \\ ok</b>");
    }

    @Test
    void nullValuesBecomeEmpty() {
        var values = new HashMap<String, String>();
        values.put("a", null);
        assertThat(TemplateRenderer.render("[{{a}}]", values, true)).isEqualTo("[]");
        assertThat(TemplateRenderer.render(null, values, true)).isNull();
    }
}
