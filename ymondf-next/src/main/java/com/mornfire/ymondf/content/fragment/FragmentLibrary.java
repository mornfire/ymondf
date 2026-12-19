package com.mornfire.ymondf.content.fragment;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public final class FragmentLibrary {
    private volatile List<FragmentArticle> articles = List.of();
    private volatile Map<Integer, FragmentArticle> byNumber = Map.of();

    public void replace(Map<Integer, FragmentArticle> loaded) {
        List<FragmentArticle> sorted = new ArrayList<>(loaded.values());
        sorted.sort(Comparator.comparingInt(FragmentArticle::number));
        Map<Integer, FragmentArticle> index = new LinkedHashMap<>();
        for (FragmentArticle article : sorted) {
            index.put(article.number(), article);
        }
        this.articles = List.copyOf(sorted);
        this.byNumber = Map.copyOf(index);
    }

    public List<FragmentArticle> all() {
        return articles;
    }

    public Optional<FragmentArticle> byNumber(int number) {
        return Optional.ofNullable(byNumber.get(number));
    }

    public boolean contains(int number) {
        return byNumber.containsKey(number);
    }

    public int total() {
        return articles.size();
    }

    public List<FragmentArticle> series(String name) {
        return articles.stream().filter(article -> article.series().equals(name)).toList();
    }
}
