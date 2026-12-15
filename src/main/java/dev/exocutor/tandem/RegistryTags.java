package dev.exocutor.tandem;

import dev.exocutor.tandem.mixin.HolderTagsAccess;
import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import net.minecraft.core.Holder.Reference;
import net.minecraft.core.Registry;
import net.minecraft.core.Registry.PendingTags;
import net.minecraft.core.RegistryAccess;
import net.minecraft.tags.TagLoader.LoadResult;

public final class RegistryTags {
  private static RegistryTags installed;
  private static boolean restoring;
  private final Map<Registry<?>, RegistryTags.Entry> entries;
  private final Map<RegistryTags, List<Runnable>> transitions = new WeakHashMap<>();

  private RegistryTags(Map<Registry<?>, RegistryTags.Entry> var1) {
    this.entries = Collections.unmodifiableMap(var1);
  }

  public static RegistryTags capture(RegistryAccess var0) {
    IdentityHashMap var1 = new IdentityHashMap();
    var0.registries().forEach(var1x -> var1.put(var1x.value(), snapshot(var1x.value())));
    RegistryTags var2 = new RegistryTags(var1);
    installed = var2;
    return var2;
  }

  private static <T> RegistryTags.Entry snapshot(Registry<T> var0) {
    LinkedHashMap var1 = new LinkedHashMap();
    var0.getTags().forEach(var1x -> var1.put(var1x.key(), var1x.stream().toList()));
    IdentityHashMap var2 = new IdentityHashMap();
    var0.listElements().forEach(var1x -> var2.put(var1x, ((HolderTagsAccess) var1x).tandem$tags()));
    return new RegistryTags.Entry(
        Collections.unmodifiableMap(var1),
        var0.prepareTagReload(new LoadResult(var0.key(), var1)),
        var2);
  }

  public static boolean restoring() {
    return restoring && Tandem.client().isSameThread();
  }

  public void bind() {
    if (installed != this) {
      if (installed != null) {
        List<Runnable> var1 = this.transitions.computeIfAbsent(installed, this::transitionFrom);
        restoring = true;

        try {
          var1.forEach(Runnable::run);
        } finally {
          restoring = false;
        }
      }

      installed = this;
    }
  }

  private List<Runnable> transitionFrom(RegistryTags var1) {
    ArrayList<Runnable> var2 = new ArrayList<>();
    this.entries.forEach(
        (var2x, var3) -> {
          RegistryTags.Entry var4 = var1.entries.get(var2x);
          if (var4 != null && !var3.values.equals(var4.values)) {
            var2.add(var3.pending::apply);
            var3.memberships.forEach(
                (var2xx, var3x) -> {
                  if (!var3x.equals(var4.memberships.get(var2xx))) {
                    var2.add(() -> ((HolderTagsAccess) var2xx).tandem$tags(var3x));
                  }
                });
          }
        });
    return List.copyOf(var2);
  }

  private record Entry(
      Map<?, ?> values, PendingTags<?> pending, Map<Reference<?>, Set<?>> memberships) {}
}
