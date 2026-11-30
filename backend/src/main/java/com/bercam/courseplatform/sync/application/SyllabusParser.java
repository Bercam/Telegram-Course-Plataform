package com.bercam.courseplatform.sync.application;

import com.bercam.courseplatform.sync.domain.ParsedSyllabus;
import com.bercam.courseplatform.sync.domain.SyllabusModule;
import com.bercam.courseplatform.sync.domain.SyllabusTopic;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Parser de sumários/índices de cursos do Telegram.
 * Identifica padrões estruturados:
 * = [Módulo]
 * == [Tópico]
 * #Hashtag (ex: #F001, #Material001)
 */
@Component
public class SyllabusParser {

    private static final Logger logger = LoggerFactory.getLogger(SyllabusParser.class);

    // Regex para hashtags: # seguido de letra(s) e número(s) ou alfanuméricos (ex: #F001, #Material001, #Aula01, #01, etc.)
    private static final Pattern HASHTAG_PATTERN = Pattern.compile("#([A-Za-z0-9_-]+)");

    // Regex para remover emojis de cabeçalho decorativos (sem remover operadores como =)
    private static final Pattern LEADING_DECORATION = Pattern.compile("^[\\p{So}📁📂📌📚🎬⭐🔹🔸▫️➡️🎯🚀💡🏷️▪️⚠️]+\\s*");

    // Regex para títulos explícitos de módulo (Módulo 01, Capítulo 1, etc.)
    private static final Pattern MODULE_KEYWORD_PATTERN = Pattern.compile("^(M[oó]dulo\\s+[0-9A-Za-z]+|Cap[ií]tulo\\s+[0-9]+|Parte\\s+[0-9]+|Se[cç][aã]o\\s+[0-9]+)\\s*[-.:]?", Pattern.CASE_INSENSITIVE);

    public ParsedSyllabus parse(String text) {
        if (text == null || text.isBlank()) {
            return new ParsedSyllabus(List.of());
        }

        List<SyllabusModule> modules = new ArrayList<>();
        SyllabusModule currentModule = null;
        List<SyllabusTopic> currentModuleTopics = new ArrayList<>();

        SyllabusTopic currentTopic = null;
        List<String> currentTopicHashtags = new ArrayList<>();

        String[] lines = text.split("\\r?\\n");

        for (String rawLine : lines) {
            String line = rawLine.trim();
            if (line.isBlank()) {
                continue;
            }

            // Limpa emojis decorativos de início de linha para análise sintática limpa
            String cleanLine = LEADING_DECORATION.matcher(line).replaceFirst("").trim();

            // Detecta Tópico: começa com "==" ou "= ="
            if (cleanLine.startsWith("==")) {
                // Salva tópico anterior se tiver hashtags associadas
                if (currentTopic != null && !currentTopicHashtags.isEmpty()) {
                    currentModuleTopics.add(new SyllabusTopic(currentTopic.topicTitle(), new ArrayList<>(currentTopicHashtags)));
                    currentTopicHashtags.clear();
                }

                String topicTitle = cleanLine.replaceFirst("^==+\\s*", "").trim();
                currentTopic = new SyllabusTopic(topicTitle, new ArrayList<>());

                // Se ainda não temos um módulo pai, cria um módulo Geral
                if (currentModule == null) {
                    currentModule = new SyllabusModule("Geral", currentModuleTopics);
                }
                continue;
            }

            // Detecta Módulo com "=" ou com palavra-chave explícita (ex: "Módulo 1", "Capítulo 2")
            boolean isExplicitModule = cleanLine.startsWith("=") && !cleanLine.startsWith("==");
            boolean isKeywordModule = !cleanLine.contains("#") && MODULE_KEYWORD_PATTERN.matcher(cleanLine).find();

            if (isExplicitModule || isKeywordModule) {
                // Salva tópico anterior se tiver hashtags
                if (currentTopic != null && !currentTopicHashtags.isEmpty()) {
                    currentModuleTopics.add(new SyllabusTopic(currentTopic.topicTitle(), new ArrayList<>(currentTopicHashtags)));
                    currentTopic = null;
                    currentTopicHashtags.clear();
                }

                // Salva módulo anterior se tiver tópicos
                if (currentModule != null && !currentModuleTopics.isEmpty()) {
                    modules.add(new SyllabusModule(currentModule.moduleTitle(), new ArrayList<>(currentModuleTopics)));
                    currentModuleTopics = new ArrayList<>();
                }

                String title = cleanLine.replaceFirst("^=\\s*", "").trim();
                currentModule = new SyllabusModule(title, currentModuleTopics);
                // Prepara tópico caso venham hashtags diretamente abaixo sem "=="
                currentTopic = new SyllabusTopic(title, new ArrayList<>());
                continue;
            }

            // Detecta Hashtags na linha
            Matcher matcher = HASHTAG_PATTERN.matcher(line);
            boolean foundHashtag = false;
            while (matcher.find()) {
                foundHashtag = true;
                String tag = matcher.group(0).trim().toUpperCase();
                currentTopicHashtags.add(tag);
            }

            // Se a linha tem título textual sem "=" mas logo antes de hashtags (ou "Materiais")
            if (!foundHashtag && (cleanLine.toLowerCase().startsWith("material") || cleanLine.toLowerCase().startsWith("materiais") || cleanLine.toLowerCase().startsWith("módulo") || cleanLine.toLowerCase().startsWith("modulo"))) {
                if (currentTopic != null) {
                    currentModuleTopics.add(new SyllabusTopic(currentTopic.topicTitle(), new ArrayList<>(currentTopicHashtags)));
                    currentTopicHashtags.clear();
                }
                if (currentModule == null) {
                    currentModule = new SyllabusModule("Geral", currentModuleTopics);
                }
                currentTopic = new SyllabusTopic(cleanLine, new ArrayList<>());
            }
        }

        // Fecha último tópico se tiver hashtags
        if (currentTopic != null && !currentTopicHashtags.isEmpty()) {
            currentModuleTopics.add(new SyllabusTopic(currentTopic.topicTitle(), new ArrayList<>(currentTopicHashtags)));
        }

        // Fecha último módulo
        if (currentModule != null && !currentModuleTopics.isEmpty()) {
            modules.add(new SyllabusModule(currentModule.moduleTitle(), new ArrayList<>(currentModuleTopics)));
        }

        logger.info("Parsed syllabus: {} módulos identificados.", modules.size());
        return new ParsedSyllabus(modules);
    }
}
