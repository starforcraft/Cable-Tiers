package com.ultramega.cabletiers.common.utils;

import com.refinedmods.refinedstorage.common.api.support.resource.PlatformResourceKey;
import com.refinedmods.refinedstorage.common.api.support.resource.ResourceTag;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public final class TagsCache {
    // Used by both the client and the server thread
    private static final Map<PlatformResourceKey, List<ResourceTag>> CACHE = new ConcurrentHashMap<>();

    private TagsCache() {
    }

    public static List<ResourceTag> get(final PlatformResourceKey resource) {
        return CACHE.computeIfAbsent(resource, TagsCache::computeTags);
    }

    public static void invalidateAll() {
        CACHE.clear();
    }

    private static List<ResourceTag> computeTags(final PlatformResourceKey resource) {
        return Collections.unmodifiableList(resource.getTags());
    }
}
