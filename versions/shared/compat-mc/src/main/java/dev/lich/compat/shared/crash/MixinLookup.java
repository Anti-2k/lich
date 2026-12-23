package dev.lich.compat.shared.crash;

import java.lang.annotation.Annotation;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;

/**
 * Which Mixins changed a class of the game, asked of the Mixin that runs, whoever brought it: Lich's with Lich mods, or a
 * Forge mod's own. By reflection for that reason, and because Mixin has no API for it.
 */
interface MixinLookup {
    /** A Mixin and the config that lists it. */
    record Applied(String config, String mixin) {
        String simpleName() {
            return mixin.substring(mixin.lastIndexOf('.') + 1);
        }
    }

    /** The Mixins on class {@code className}. */
    List<Applied> on(String className);

    /** The Mixin class that method {@code method} of {@code className} was merged from, or {@code null} if it's the class's own. */
    String mergedFrom(String className, String method);

    static MixinLookup ofGame(ClassLoader game) {
        return new MixinLookup() {
            @Override
            public List<Applied> on(String className) {
                List<Applied> applied = new ArrayList<>();
                try {
                    Class<?> infos = Class.forName("org.spongepowered.asm.mixin.transformer.ClassInfo", true, game);
                    Object info = infos.getMethod("fromCache", String.class).invoke(null, className.replace('.', '/'));
                    if (info == null) {
                        return applied;
                    }
                    Field mixins = infos.getDeclaredField("mixins");
                    mixins.setAccessible(true);
                    Class<?> mixinInfo = Class.forName("org.spongepowered.asm.mixin.extensibility.IMixinInfo", false, game);
                    Method config = mixinInfo.getMethod("getConfig");
                    Method configName = config.getReturnType().getMethod("getName");
                    Method name = mixinInfo.getMethod("getClassName");
                    for (Object mixin : (Iterable<?>) mixins.get(info)) {
                        applied.add(new Applied((String) configName.invoke(config.invoke(mixin)), (String) name.invoke(mixin)));
                    }
                } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
                    // No Mixin runs, or one with other insides: then there's nothing to say about Mixins.
                    return applied;
                }
                return applied;
            }

            @Override
            public String mergedFrom(String className, String method) {
                try {
                    // It's in the stack trace, so it's loaded already.
                    for (Method candidate : Class.forName(className, false, game).getDeclaredMethods()) {
                        if (!candidate.getName().equals(method)) {
                            continue;
                        }
                        for (Annotation annotation : candidate.getAnnotations()) {
                            Class<?> type = annotation.annotationType();
                            if (type.getSimpleName().equals("MixinMerged")) {
                                return (String) type.getMethod("mixin").invoke(annotation);
                            }
                        }
                    }
                } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
                    return null;
                }
                return null;
            }
        };
    }
}
