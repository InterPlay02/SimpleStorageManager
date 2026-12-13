package net.interplay.simplestoragemanager.logic;

import java.util.Locale;
import java.util.regex.Pattern;

public final class StorageSearch {
    private static final Pattern NON_ALPHANUM = Pattern.compile("[^a-z0-9]");

    private StorageSearch() {
    }

    public static boolean matches(String name, String query) {
        if (query == null || query.isBlank()) {
            return true;
        }
        return name != null && name.toLowerCase(Locale.ROOT).contains(query.toLowerCase(Locale.ROOT));
    }

    /**
     * Indica se o item pertence ao mod indicado pelo termo digitado após {@code @}.
     * Considera tanto o identificador do mod (namespace do item) quanto o nome de
     * exibição do mod, ignorando maiúsculas e minúsculas.
     *
     * <p>O namespace do mod costuma não ter espaços (ex. {@code storagedrawers}), enquanto
     * o usuário pode digitar com espaços (ex. {@code @storage drawers}). Por isso o
     * namespace é normalizado (removendo espaços e caracteres não alfanuméricos) antes
     * da comparação com o termo, também normalizado.
     */
    public static boolean matchesMod(String modNamespace, String modDisplayName, String term) {
        if (term == null || term.isBlank()) {
            return false;
        }
        String t = term.toLowerCase(Locale.ROOT);

        // Compara com o identificador do mod (namespace), normalizando espaços
        // para que "@storage drawers" encontre o mod "storagedrawers".
        if (modNamespace != null) {
            String normalizedNs = NON_ALPHANUM.matcher(modNamespace.toLowerCase(Locale.ROOT)).replaceAll("");
            String normalizedTerm = NON_ALPHANUM.matcher(t).replaceAll("");
            if (!normalizedTerm.isEmpty() && normalizedNs.equals(normalizedTerm)) {
                return true;
            }
            // Também compara exato, para termos sem espaços (ex. "@minecraft").
            if (modNamespace.toLowerCase(Locale.ROOT).equals(t)) {
                return true;
            }
        }

        // Compara com o nome de exibição do mod (ex. "@storage drawers" encontra "Storage Drawers").
        if (modDisplayName != null && modDisplayName.toLowerCase(Locale.ROOT).contains(t)) {
            return true;
        }

        return false;
    }
}
