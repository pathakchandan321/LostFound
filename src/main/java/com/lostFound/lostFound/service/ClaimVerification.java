package com.lostFound.lostFound.service;

import java.text.Normalizer;
import java.util.*;

public final class ClaimVerification {
    private ClaimVerification() {}

    private static Set<String> words(String text) {
        Set<String> result = new LinkedHashSet<>();
        if (text == null) return result;
        String normalized = Normalizer.normalize(text, Normalizer.Form.NFKC).toLowerCase(Locale.ROOT);
        for (String word : normalized.split("[^\\p{L}\\p{M}\\p{N}]+")) {
            if (word.length() >= 3) result.add(word);
        }
        return result;
    }

    private static String clean(String answer) {
        String value = answer == null ? "" : answer.replaceAll("(?U)\\s+", " ").strip();
        if (value.length() < 8 || value.length() > 240 || words(value).isEmpty())
            throw new IllegalArgumentException("Give a specific answer of 8 to 240 characters for each question.");
        return value;
    }

    public static String review(String detail, String circumstances, String description,
                                String lostLocation, String itemName, String publicLocation) {
        String feature = clean(detail);
        String context = clean(circumstances);
        if (feature.equalsIgnoreCase(context))
            throw new IllegalArgumentException("Please give different answers for the two questions.");
        Set<String> privateWords = words(description);
        privateWords.removeAll(words(itemName));
        privateWords.removeAll(words(publicLocation));
        privateWords.removeAll(Set.of("the","and","with","has","was","this","that","from","for","item","hai","aur"));
        boolean featureOverlap = !Collections.disjoint(privateWords, words(feature));
        boolean locationOverlap = !Collections.disjoint(words(lostLocation), words(context));
        return "Keyword checks only — confirm ownership in person.\n"
            + "Finder description: " + (featureOverlap ? "shared words" : "no clear overlap")
            + " · Lost location: " + (locationOverlap ? "shared words" : "no clear overlap")
            + "\nIdentifying detail: " + feature + "\nWhere and when: " + context;
    }
}
