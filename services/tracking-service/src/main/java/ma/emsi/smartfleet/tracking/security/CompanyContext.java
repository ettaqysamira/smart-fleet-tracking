package ma.emsi.smartfleet.tracking.security;

/** Contexte d'entreprise courant (isolation stricte, alimenté par le filtre d'en-tête). */
public final class CompanyContext {

    private static final ThreadLocal<Long> CURRENT = new ThreadLocal<>();

    private CompanyContext() {
    }

    public static void set(Long companyId) {
        CURRENT.set(companyId);
    }

    public static Long get() {
        return CURRENT.get();
    }

    /** Renvoie l'entreprise courante ou lève une exception si absente. */
    public static Long require() {
        Long id = CURRENT.get();
        if (id == null) {
            throw new IllegalStateException("Contexte entreprise absent (header X-Company-Id requis)");
        }
        return id;
    }

    public static void clear() {
        CURRENT.remove();
    }
}