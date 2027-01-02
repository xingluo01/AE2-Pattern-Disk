package io.github.lounode.ae2pattern.integration.ae2lt.matrix;

import java.lang.reflect.Constructor;

import com.moakiee.ae2lt.blockentity.MatrixPatternStorageBlockEntity;

/**
 * 构造 AE2LT 样板迁移器的目标槽记录。
 *
 * <p>上游只把 {@code MatrixPatternMigration.TargetSlot} 作为内部记录使用，没有公开构造入口；
 * 这里只缓存它的构造器，用于把矩阵样板磁盘仓作为迁移目标塞进迁移器的空槽队列。</p>
 */
public final class MatrixMigrationTargetSlot {

    private static final Constructor<?> CONSTRUCTOR = resolve();

    private static Constructor<?> resolve() {
        try {
            Class<?> type = Class.forName("com.moakiee.ae2lt.logic.craft.migration.MatrixPatternMigration$TargetSlot");
            Constructor<?> constructor = type.getDeclaredConstructor(MatrixPatternStorageBlockEntity.class, int.class);
            constructor.setAccessible(true);
            return constructor;
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("AE2LT 迁移目标槽结构不匹配", e);
        }
    }

    public static Object create(MatrixPatternStorageBlockEntity storage, int slot) {
        try {
            return CONSTRUCTOR.newInstance(storage, slot);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("无法创建 AE2LT 迁移目标槽", e);
        }
    }

    private MatrixMigrationTargetSlot() {}
}
