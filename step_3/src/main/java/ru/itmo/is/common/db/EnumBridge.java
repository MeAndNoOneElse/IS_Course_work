package ru.itmo.is.common.db;

import java.util.Locale;

/**
 * Bridges API enums (UPPERCASE) and PostgreSQL enum labels (lowercase).
 *
 * <p>Two enum families are used deliberately (PLAYBOOK §5.2, DEV-2): {@code *Db} constants
 * equal the PostgreSQL enum labels and are persisted by JPA; {@code *Api} constants are
 * serialized as UPPERCASE in JSON.
 */
public final class EnumBridge {

    private EnumBridge() {
    }

    public static <A extends Enum<A>, D extends Enum<D>> D toDb(A apiValue, Class<D> dbType) {
        if (apiValue == null) {
            return null;
        }
        return Enum.valueOf(dbType, apiValue.name().toLowerCase(Locale.ROOT));
    }

    public static <D extends Enum<D>, A extends Enum<A>> A toApi(D dbValue, Class<A> apiType) {
        if (dbValue == null) {
            return null;
        }
        return Enum.valueOf(apiType, dbValue.name().toUpperCase(Locale.ROOT));
    }
}