package com.vaultnote.vaultnote;

import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Component
public class NoteProcessor {

    private static final Map<String, Set<String>> TAG_KEYWORDS = new LinkedHashMap<>();

    static {
        TAG_KEYWORDS.put("work", Set.of("meeting", "schedule", "call", "deadline", "project", "email", "client"));
        TAG_KEYWORDS.put("food", Set.of("recipe", "cook", "dinner", "lunch", "breakfast", "restaurant", "eat"));
        TAG_KEYWORDS.put("fitness", Set.of("workout", "gym", "run", "exercise", "training", "yoga"));
        TAG_KEYWORDS.put("shopping", Set.of("buy", "shopping", "store", "purchase", "cart", "order"));
        TAG_KEYWORDS.put("travel", Set.of("flight", "hotel", "trip", "vacation", "airport", "travel"));
    }

    public int countWords(String content) {
        if (content == null || content.isBlank()) {
            return 0;
        }
        return content.trim().split("\\s+").length;
    }

    public String detectTags(String content) {
        if (content == null || content.isBlank()) {
            return "";
        }

        String[] words = content.toLowerCase().split("\\W+");
        List<String> matchedTags = new ArrayList<>();

        for (Map.Entry<String, Set<String>> entry : TAG_KEYWORDS.entrySet()) {
            String tag = entry.getKey();
            Set<String> keywords = entry.getValue();

            for (String word : words) {
                if (keywords.contains(word)) {
                    matchedTags.add(tag);
                    break;
                }
            }
        }

        return String.join(",", matchedTags);
    }
}