package com.bercam.courseplatform.sync;

import com.bercam.courseplatform.sync.application.SyllabusParser;
import com.bercam.courseplatform.sync.domain.ParsedSyllabus;
import com.bercam.courseplatform.sync.domain.SyllabusModule;
import com.bercam.courseplatform.sync.domain.SyllabusTopic;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class SyllabusParserTest {

    private final SyllabusParser parser = new SyllabusParser();

    @Test
    @DisplayName("Deve extrair módulos, tópicos e hashtags com perfeição a partir do padrão DevQuest/Telegram")
    void testParseDevQuestPattern() {
        String input = """
                DevQuest - Dev em Dobro
                ⚠️ Clique para ver o sumário ⚠️

                Clique nas # para acessar o conteúdo rapidamente:

                Materiais
                #Material001

                = 1. DevQuest FrontEnd
                == 1. Introdução (NÃO PULE!)
                #F001 #F002 #F003 #F004 #F005 #F006 #F007

                == 2. Planejando a Jornada (Pilar do Planejamento)
                #F008 #F009 #F010 #F011

                == 3. Usando o Terminal
                #F012 #F013 #F014 #F015 #F016 #F017 #F018 #F019

                = 2. Backend Java
                == 1. Spring Boot Básico
                #F020 #F021
                """;

        ParsedSyllabus syllabus = parser.parse(input);

        assertThat(syllabus.isEmpty()).isFalse();
        assertThat(syllabus.modules()).hasSize(3); // Geral (com Materiais), Módulo 1, Módulo 2

        SyllabusModule mod1 = syllabus.modules().get(1);
        assertThat(mod1.moduleTitle()).isEqualTo("1. DevQuest FrontEnd");
        assertThat(mod1.topics()).hasSize(3);

        SyllabusTopic topic1 = mod1.topics().get(0);
        assertThat(topic1.topicTitle()).isEqualTo("1. Introdução (NÃO PULE!)");
        assertThat(topic1.hashtags()).containsExactly("#F001", "#F002", "#F003", "#F004", "#F005", "#F006", "#F007");

        SyllabusTopic topic2 = mod1.topics().get(1);
        assertThat(topic2.topicTitle()).isEqualTo("2. Planejando a Jornada (Pilar do Planejamento)");
        assertThat(topic2.hashtags()).containsExactly("#F008", "#F009", "#F010", "#F011");

        SyllabusModule mod2 = syllabus.modules().get(2);
        assertThat(mod2.moduleTitle()).isEqualTo("2. Backend Java");
        assertThat(mod2.topics()).hasSize(1);
        assertThat(mod2.topics().get(0).hashtags()).containsExactly("#F020", "#F021");
    }
}
