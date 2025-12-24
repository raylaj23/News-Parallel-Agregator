import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.core.type.TypeReference;

import java.util.concurrent.BrokenBarrierException;
import java.util.concurrent.CyclicBarrier;
import java.util.*;
import java.io.*;

public class MyThread extends Thread {
    private String[] jsonFiles, inputFiles;
    private int start;
    private int end;
    private int id;

    private static final ObjectMapper objectMapper = new ObjectMapper();

    // all articles
    public static Map<String, Article> possibleArticles = new HashMap<>();
    public static Map<String, String> titleMapUuid = new HashMap<>();
    public static Set<String> badUuids = new HashSet<>();
    public static Set<String> badTitles = new HashSet<>();
    private static List<StringBuilder> articleOutputs = new ArrayList<>();
    private static List<Article> articles = new ArrayList<>();

    // categories.txt
    private static int nrCateg;
    public static Map<String, List<String>> finalCategs = new HashMap<>();
    private static List<Map<String, List<String>>> localCategs = new ArrayList<>();

    // languages.txt
    private static int nrLangs;
    public static Map<String, List<String>> finalLangs = new HashMap<>();
    private static List<Map<String, List<String>>> localLangs = new ArrayList<>();

    // english words
    private static int nrEngWords;
    public static Set<String> EngLinkWords = new HashSet<>();
    private static List<Map<String, Integer>> localWordCounts = new ArrayList<>();
    public static Map<String, Integer> finalWordCounts = new HashMap<>();
    private static List<Map.Entry<String, Integer>> listWordsCounts = new ArrayList<>();
    private static List<StringBuilder> wordOutputs = new ArrayList<>();

    // report.txt
    public static int duplicates = 0;

    // best author
    public static List<Map<String, Integer>> localAuthors = new ArrayList<>();
    public static Map<String, Integer> finalAuthors = new HashMap<>();
    public static Map.Entry<String, Integer> finalMaxAuthor = null;

    // top language
    public static List<Map<String, Integer>> localLangCounts = new ArrayList<>();
    public static Map<String, Integer> finalLangCounts = new HashMap<>();
    public static Map.Entry<String, Integer> finalMaxLangCount = null;

    // top category
    public static List<Map<String, Integer>> localCategCount = new ArrayList<>();
    public static Map<String, Integer> finalCategCounts = new HashMap<>();
    public static Map.Entry<String, Integer> finalMaxCategCount = null;

    // top keyword english
    public static Map.Entry<String, Integer> topKeywordEn = null;

    private CyclicBarrier barrier;
    private static final Object lock = new Object();

    public MyThread(int id, String[] jsonFiles, String[] inputFiles, CyclicBarrier barrier) {
        this.id = id;
        this.jsonFiles = jsonFiles;

        int chunk = (Tema1.nrJsonFiles + Tema1.numThreads - 1) / Tema1.numThreads;
        this.start = id * chunk;
        this.end = Math.min(Tema1.nrJsonFiles, (id + 1) * chunk);

        this.inputFiles = inputFiles;
        this.barrier = barrier;
    }

    @Override
    public void run() {
        // read json files and build articles list
        for (int i = start; i < end; i++) {
            String jsonFilePath = jsonFiles[i];

            List<Article> currArticles = new ArrayList<>();

            try {
                File jsonFile = new File(jsonFilePath);
                currArticles = objectMapper.readValue(jsonFile, new TypeReference<List<Article>>() {
                });

            } catch (IOException e) {
                e.printStackTrace();
            }

            for (Article art : currArticles) {
                processArticle(art);
            }
        }

        int chunk = (Tema1.nrInputFiles + Tema1.numThreads - 1) / Tema1.numThreads;
        this.start = id * chunk;
        this.end = Math.min(Tema1.nrInputFiles, (id + 1) * chunk);

        // read input files and init global structures
        for (int i = start; i < end; i++) {
            try {
                Scanner inputScanner = new Scanner(new File(inputFiles[i]));

                // languages
                if (i == 0) {
                    nrLangs = inputScanner.nextInt();
                    inputScanner.nextLine();

                    for (int l = 0; l < nrLangs; l++) {
                        String lang = inputScanner.nextLine();

                        List<String> valLang = new ArrayList<>();

                        finalLangs.put(lang, valLang);
                    }

                    // categories
                } else if (i == 1) {
                    nrCateg = inputScanner.nextInt();
                    inputScanner.nextLine();

                    for (int c = 0; c < nrCateg; c++) {
                        String categ = inputScanner.nextLine();
                        categ = parseCateg(categ);

                        List<String> valCateg = new ArrayList<>();

                        finalCategs.put(categ, valCateg);
                    }

                    // english words
                } else if (i == 2) {
                    nrEngWords = inputScanner.nextInt();
                    inputScanner.nextLine();

                    for (int w = 0; w < nrEngWords; w++) {
                        String word = inputScanner.nextLine();
                        EngLinkWords.add(word);
                    }
                }

                inputScanner.close();
            } catch (IOException e) {
                e.printStackTrace();
            }
        }

        awaitBarrier();

        // create articles, sort them and initialize local structures
        if (id == 0) {
            articles.addAll(possibleArticles.values());

            Collections.sort(articles);

            // initialize local structures
            for (int t = 0; t < Tema1.numThreads; t++) {
                articleOutputs.add(new StringBuilder());

                wordOutputs.add(new StringBuilder());

                localWordCounts.add(new HashMap<>());

                localAuthors.add(new HashMap<>());
                localLangCounts.add(new HashMap<>());
                localCategCount.add(new HashMap<>());

                Map<String, List<String>> localMapCategs = new HashMap<>();
                for (Map.Entry<String, List<String>> entry : finalCategs.entrySet()) {
                    localMapCategs.put(entry.getKey(), new ArrayList<>(entry.getValue()));
                }
                localCategs.add(localMapCategs);

                Map<String, List<String>> localMapLangs = new HashMap<>();
                for (Map.Entry<String, List<String>> entry : finalLangs.entrySet()) {
                    localMapLangs.put(entry.getKey(), new ArrayList<>(entry.getValue()));
                }
                localLangs.add(localMapLangs);
            }
        }

        awaitBarrier();

        chunk = (articles.size() + Tema1.numThreads - 1) / Tema1.numThreads;
        this.start = id * chunk;
        this.end = Math.min(articles.size(), (id + 1) * chunk);

        // process articles
        for (int i = start; i < end; i++) {
            Article art = articles.get(i);
            // categories.txt + top category
            handleCategories(art, localCategs.get(id), localCategCount.get(id));

            // languages.txt
            handleLanguage(art, localLangs.get(id));

            // keywords count
            handleLocalKeywordsCount(art, localWordCounts.get(id));

            // best author
            localBestAuthor(art, localAuthors.get(id));

            // top language
            localTopLanguage(art, localLangCounts.get(id));
        }

        awaitBarrier();

        // collect categories, languages, keyword counts, best author, top language,
        // top category
        if (id == 0) {
            collectCategories();
        }
        if (id == 1 % Tema1.numThreads) {
            collectLanguages();
        }
        if (id == 2 % Tema1.numThreads) {
            collectWordCounts();
            // sort the words for keywords_count.txt
            sortKeywordCounts();
        }
        if (id == 3 % Tema1.numThreads) {
            collectBestAuthor();
        }
        if (id == 4 % Tema1.numThreads) {
            collectTopLanguage();
        }
        if (id == 5 % Tema1.numThreads) {
            collectTopCategory();
        }
        if (id == 6 % Tema1.numThreads) {
            // sort articles after published, then uuid for all_articles.txt
            Collections.sort(articles, (a1, a2) -> {
                int publishedComp = a2.getPublished().compareTo(a1.getPublished());
                if (publishedComp != 0) {
                    return publishedComp;
                }
                return a1.getUuid().compareTo(a2.getUuid());
            });
        }

        awaitBarrier();

        // write categories to files
        writeCategories();

        // write languages to files
        writeLanguages();

        // put the output for all_articles.txt in articleOutputs[id]
        for (int i = start; i < end; i++) {
            Article art = articles.get(i);

            createAllArticlesOutput(art, articleOutputs.get(id));
        }

        chunk = (listWordsCounts.size() + Tema1.numThreads - 1) / Tema1.numThreads;
        int startWord = id * chunk;
        int endWord = Math.min(listWordsCounts.size(), (id + 1) * chunk);

        // put the output for keywords_count.txt in wordOutputs[id]
        for (int i = startWord; i < endWord; i++) {
            createWordsOutput(listWordsCounts.get(i), wordOutputs.get(id));
        }

        awaitBarrier();

        // writes all_articles.txt and report.txt
        if (id == 0 % Tema1.numThreads) {
            writeAllArticles();
        }
        if (id == 1 % Tema1.numThreads) {
            writeKeywordCounts();
        }
        if (id == 2 % Tema1.numThreads) {
            writeReport();
        }
    }

    // categories txt + top category
    private void writeCategories() {
        List<String> categKeys = new ArrayList<>(finalCategs.keySet());

        int chunk = (categKeys.size() + Tema1.numThreads - 1) / Tema1.numThreads;
        int startCateg = id * chunk;
        int endCateg = Math.min(categKeys.size(), (id + 1) * chunk);

        for (int i = startCateg; i < endCateg; i++) {
            String categ = categKeys.get(i);
            List<String> uuids = finalCategs.get(categ);

            if (!uuids.isEmpty())
                writeUuids(categ, uuids);
        }
    }

    private void handleCategories(Article art, Map<String, List<String>> localCategs, Map<String, Integer> localCount) {
        // no repeated categories
        Set<String> artCategs = new HashSet<>(art.getCategories());

        List<String> parsedCategs = new ArrayList<>();

        Boolean ok = true;
        // parse categories first of all
        for (String categ : artCategs) {
            categ = parseCateg(categ);
            parsedCategs.add(categ);

            localCount.put(categ, localCount.getOrDefault(categ, 0) + 1);

            // exclude article for categories.txt if any category is not in categories.txt
            if (!finalCategs.containsKey(categ)) {
                ok = false;
            }
        }

        if (!ok) {
            return;
        }

        // add uuids to local category map
        for (String categ : parsedCategs) {
            List<String> uuids = localCategs.get(categ);
            String uuid = art.getUuid();

            if (!uuids.contains(uuid)) {
                uuids.add(uuid);
                localCategs.replace(categ, uuids);
            }
        }
    }

    private void collectCategories() {
        // get them in order (articles are sorted)
        finalCategs = localCategs.get(0);

        for (int i = 1; i < Tema1.numThreads; i++) {
            Map<String, List<String>> currMap = localCategs.get(i);

            for (Map.Entry<String, List<String>> entry : currMap.entrySet()) {
                String categ = entry.getKey();
                List<String> uuids = entry.getValue();

                List<String> finalUuids = finalCategs.get(categ);
                finalUuids.addAll(uuids);
                finalCategs.replace(categ, finalUuids);
            }
        }
    }

    // languages txt
    private void writeLanguages() {
        List<String> langKeys = new ArrayList<>(finalLangs.keySet());
        int chunk = (langKeys.size() + Tema1.numThreads - 1) / Tema1.numThreads;
        int startLang = id * chunk;
        int endLang = Math.min(langKeys.size(), (id + 1) * chunk);

        for (int i = startLang; i < endLang; i++) {
            String lang = langKeys.get(i);
            List<String> uuids = finalLangs.get(lang);

            if (!uuids.isEmpty())
                writeUuids(lang, uuids);
        }
    }

    private void handleLanguage(Article art, Map<String, List<String>> localLangs) {
        String lang = art.getLanguage();

        // exclude article if language is not in languages.txt
        if (!finalLangs.containsKey(lang)) {
            return;
        }

        List<String> uuids = localLangs.get(lang);
        String uuid = art.getUuid();

        // add uuids to local language map
        if (!uuids.contains(uuid)) {
            uuids.add(uuid);
            localLangs.replace(lang, uuids);
        }
    }

    private void collectLanguages() {
        // get them in order (articles are sorted)
        finalLangs = localLangs.get(0);

        for (int i = 1; i < Tema1.numThreads; i++) {
            Map<String, List<String>> currMap = localLangs.get(i);
            for (Map.Entry<String, List<String>> entry : currMap.entrySet()) {
                String lang = entry.getKey();
                List<String> uuids = entry.getValue();

                List<String> finalUuids = finalLangs.get(lang);
                finalUuids.addAll(uuids);
                finalLangs.replace(lang, finalUuids);
            }
        }
    }

    // keywords_count.txt
    private void handleLocalKeywordsCount(Article art, Map<String, Integer> localCounts) {
        String lang = art.getLanguage();

        // only english articles
        if (lang.equals("english")) {
            List<String> words = parseArticleText(art);
            Set<String> uniqueWords = new HashSet<>(words);

            // count only non-link words to local map
            for (String word : uniqueWords) {
                if (!EngLinkWords.contains(word)) {
                    localCounts.put(word, localCounts.getOrDefault(word, 0) + 1);
                }
            }
        }
    }

    private void collectWordCounts() {
        for (Map<String, Integer> localMap : localWordCounts) {
            for (Map.Entry<String, Integer> entry : localMap.entrySet()) {
                String word = entry.getKey();
                int count = entry.getValue();
                finalWordCounts.put(word, finalWordCounts.getOrDefault(word, 0) + count);
            }
        }
    }

    private void sortKeywordCounts() {
        // Create list of entries for sorting
        listWordsCounts = new ArrayList<>(finalWordCounts.entrySet());

        // Sort words by count desc, then lex
        Collections.sort(listWordsCounts, (e1, e2) -> {
            int countComp = e2.getValue().compareTo(e1.getValue());
            if (countComp != 0) {
                return countComp;
            }
            return e1.getKey().compareTo(e2.getKey());
        });

        if (!listWordsCounts.isEmpty()) {
            topKeywordEn = listWordsCounts.get(0);
        }
    }

    private void writeKeywordCounts() {
        // Write to file
        try (BufferedWriter writer = new BufferedWriter(new FileWriter("keywords_count.txt"))) {
            for (StringBuilder output : wordOutputs) {
                writer.write(output.toString());
            }
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    private void createWordsOutput(Map.Entry<String, Integer> entry, StringBuilder localOutput) {
        String word = entry.getKey();
        int count = entry.getValue();
        localOutput.append(word).append(" ").append(count).append("\n");
    }

    // all_articles.txt
    private void createAllArticlesOutput(Article art, StringBuilder localOutput) {
        localOutput.append(art.getUuid()).append(" ");
        localOutput.append(art.getPublished()).append("\n");
    }

    private void writeAllArticles() {
        try (BufferedWriter writer = new BufferedWriter(new FileWriter("all_articles.txt"))) {
            for (StringBuilder output : articleOutputs) {
                writer.write(output.toString());
            }
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    // best author
    private void localBestAuthor(Article art, Map<String, Integer> localMap) {
        String author = art.getAuthor();
        if (author != null) {
            localMap.put(author, localMap.getOrDefault(author, 0) + 1);
        }
    }

    private void collectBestAuthor() {
        for (Map<String, Integer> localMap : localAuthors) {
            for (Map.Entry<String, Integer> entry : localMap.entrySet()) {
                String author = entry.getKey();
                int count = entry.getValue();
                int newCount = finalAuthors.getOrDefault(author, 0) + count;
                finalAuthors.put(author, newCount);

                // update max immediately
                if (finalMaxAuthor == null || newCount > finalMaxAuthor.getValue() ||
                        (newCount == finalMaxAuthor.getValue() && author.compareTo(finalMaxAuthor.getKey()) < 0)) {
                    finalMaxAuthor = Map.entry(author, newCount);
                }
            }
        }
    }

    // top language
    private void localTopLanguage(Article art, Map<String, Integer> localMap) {
        String lang = art.getLanguage();
        if (lang != null) {
            localMap.put(lang, localMap.getOrDefault(lang, 0) + 1);
        }
    }

    private void collectTopLanguage() {
        for (Map<String, Integer> localMap : localLangCounts) {
            for (Map.Entry<String, Integer> entry : localMap.entrySet()) {
                String lang = entry.getKey();
                int count = entry.getValue();
                int newCount = finalLangCounts.getOrDefault(lang, 0) + count;
                finalLangCounts.put(lang, newCount);

                // update max immediately
                if (finalMaxLangCount == null || newCount > finalMaxLangCount.getValue() ||
                        (newCount == finalMaxLangCount.getValue() && lang.compareTo(finalMaxLangCount.getKey()) < 0)) {
                    finalMaxLangCount = Map.entry(lang, newCount);
                }
            }
        }
    }

    // top category
    private void collectTopCategory() {
        for (Map<String, Integer> localMap : localCategCount) {
            for (Map.Entry<String, Integer> entry : localMap.entrySet()) {
                String categ = entry.getKey();
                int count = entry.getValue();
                int newCount = finalCategCounts.getOrDefault(categ, 0) + count;
                finalCategCounts.put(categ, newCount);

                // update max immediately
                if (finalMaxCategCount == null || newCount > finalMaxCategCount.getValue() ||
                        (newCount == finalMaxCategCount.getValue()
                                && categ.compareTo(finalMaxCategCount.getKey()) < 0)) {
                    finalMaxCategCount = Map.entry(categ, newCount);
                }
            }
        }
    }

    // helpers
    private void processArticle(Article art) {
        String title = art.getTitle();
        String uuid = art.getUuid();

        synchronized (lock) {
            // already marked bad
            if (badUuids.contains(uuid) || badTitles.contains(title)) {
                duplicates++;
                return;
            }

            boolean bad = false;
            String badUuid = null;

            // uuid duplicate
            if (possibleArticles.containsKey(uuid)) {
                bad = true;
                badUuid = uuid;

                // title duplicate
            } else {
                String oldUuid = titleMapUuid.get(title);
                if (oldUuid != null && !oldUuid.equals(uuid)) {
                    bad = true;
                    badUuid = oldUuid;
                }
            }

            if (bad) {
                if (badUuid != null) {
                    Article removed = possibleArticles.remove(badUuid);
                    if (removed != null) {
                        duplicates++;
                        badUuids.add(badUuid);
                        badTitles.add(removed.getTitle());
                        titleMapUuid.remove(removed.getTitle());
                    }
                }

                badUuids.add(uuid);
                badTitles.add(title);
                duplicates++;
            } else {
                possibleArticles.put(uuid, art);
                titleMapUuid.put(title, uuid);
            }
        }
    }

    private void writeUuids(String filter, List<String> uuids) {
        String fileName = filter + ".txt";
        try (BufferedWriter writer = new BufferedWriter(new FileWriter(fileName))) {
            for (String uuid : uuids) {
                writer.write(uuid);
                writer.newLine();
            }
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    private String parseCateg(String categ) {
        String noCommas = categ.replaceAll(",", "");
        return noCommas.replaceAll(" ", "_");
    }

    private List<String> parseArticleText(Article art) {
        String text = art.getText();

        text = text.toLowerCase();

        String[] words = text.split("\\s+");

        List<String> cleanWords = new ArrayList<>();
        for (String word : words) {
            String cleanWord = word.replaceAll("[^a-z]", "");
            if (!cleanWord.isEmpty()) {
                cleanWords.add(cleanWord);
            }
        }

        return cleanWords;
    }

    private void writeReport() {
        try (BufferedWriter writer = new BufferedWriter(new FileWriter("reports.txt"))) {
            writer.write("duplicates_found - " + duplicates + "\n");

            writer.write("unique_articles - " + articles.size() + "\n");

            if (finalMaxAuthor != null) {
                writer.write("best_author - " + finalMaxAuthor.getKey() + " " + finalMaxAuthor.getValue() + "\n");
            } else {
                writer.write("best_author - \n");
            }

            if (finalMaxLangCount != null) {
                writer.write(
                        "top_language - " + finalMaxLangCount.getKey() + " " + finalMaxLangCount.getValue() + "\n");
            } else {
                writer.write("top_language - \n");
            }

            if (finalMaxCategCount != null) {
                writer.write(
                        "top_category - " + finalMaxCategCount.getKey() + " " + finalMaxCategCount.getValue() + "\n");
            } else {
                writer.write("top_category - \n");
            }

            writer.write(
                    "most_recent_article - " + articles.get(0).getPublished() + " " + articles.get(0).getUrl() + "\n");

            writer.write("top_keyword_en - " + topKeywordEn.getKey() + " " + topKeywordEn.getValue() + "\n");

        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    private void awaitBarrier() {
        try {
            barrier.await();

        } catch (BrokenBarrierException | InterruptedException e) {
            e.printStackTrace();
        }
    }

}