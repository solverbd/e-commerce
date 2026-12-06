package com.zeronotzeroit.zcommerce.utility;

import java.util.*;

/** Small, local multinomial Naive Bayes router. Only confident intents receive grounded answers. */
public final class IntentModel {

    static final Map<String, String> corpus = Map.of(
        "delivery",
        "shipping delivery courier parcel fee weight cost delivery charges how much shipping home doorstep areas coverage grams kilogram এলাকা ডেলিভারি চার্জ কত ওজন কুরিয়ার",
        "track",
        "track tracking status order receipt parcel whereabouts where is my order locate order purchased history অর্ডার ট্র্যাক কোথায় রসিদ অবস্থা",
        "payment",
        "pay payment online gateway checkout cash cod cards methods collect prepaid টাকা পেমেন্ট নগদ পরিশোধ ক্যাশ অনলাইন",
        "picks",
        "picks product products item category পণ্য fruit fruits recommendation suggest recommend shopping stock buy best fresh available seasonal basket ফল পছন্দ তাজা মৌসুমি স্টক"
    );
    final Map<String, Map<String, Integer>> counts = new TreeMap<>();
    final Map<String, Integer> sizes = new HashMap<>();
    final Set<String> vocabulary = new HashSet<>();

    public IntentModel() {
        corpus.forEach((k, v) -> {
            var bag = new HashMap<String, Integer>();
            var tokens = tokens(v);
            for (String t : tokens) {
                bag.merge(t, 1, Integer::sum);
                vocabulary.add(t);
            }
            counts.put(k, bag);
            sizes.put(k, tokens.size());
        });
    }

    static List<String> tokens(String q) {
        return Arrays.asList(q.toLowerCase(Locale.ROOT).split("[^\\p{L}\\p{M}\\p{N}]+"));
    }

    public String predict(String q) {
        var words = tokens(q).stream().filter(vocabulary::contains).toList();
        if (words.isEmpty()) return "unknown";
        double best = Double.NEGATIVE_INFINITY,
            second = best;
        String label = "unknown";
        for (var en : counts.entrySet()) {
            double log = 0;
            for (String word : words)
                log += Math.log(
                    (1.0 + en.getValue().getOrDefault(word, 0)) / (sizes.get(en.getKey()) + vocabulary.size())
                );
            if (log > best) {
                second = best;
                best = log;
                label = en.getKey();
            } else second = Math.max(second, log);
        }
        return best - second > .40 ? label : "unknown";
    }
}
