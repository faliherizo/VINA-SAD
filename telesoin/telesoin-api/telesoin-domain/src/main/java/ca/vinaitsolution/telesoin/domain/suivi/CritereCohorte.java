package ca.vinaitsolution.telesoin.domain.suivi;

import java.util.Optional;
import java.util.UUID;
import java.util.Set;

/**
 * Critères de recherche et de filtrage de la cohorte (section 10.1 de l'avis).
 *
 * <p>Objet valeur plutôt qu'une suite de paramètres nullables : un critère absent est une intention,
 * pas un oubli, et le regroupement rend impossible d'inverser deux arguments de même type.
 *
 * <p>Le terme de recherche porte sur l'identifiant de l'usager et le code de protocole. Il ne porte
 * pas sur le nom : la plateforme ne détient pas d'état civil, l'identité restant au dossier source.
 */
public record CritereCohorte(String terme, Set<EtatSuivi> etats, String codeProtocole) {

    public CritereCohorte {
        terme = terme == null || terme.isBlank() ? null : terme.trim();
        etats = etats == null ? Set.of() : Set.copyOf(etats);
        codeProtocole = codeProtocole == null || codeProtocole.isBlank() ? null : codeProtocole.trim();
    }

    /** Par défaut : les suivis en cours, actifs ou temporairement suspendus. */
    public static CritereCohorte enCours() {
        return new CritereCohorte(null, Set.of(EtatSuivi.ACTIF, EtatSuivi.SUSPENDU), null);
    }

    public static CritereCohorte aucun() {
        return new CritereCohorte(null, Set.of(), null);
    }

    public Optional<String> termeEventuel() {
        return Optional.ofNullable(terme);
    }

    public Optional<String> protocoleEventuel() {
        return Optional.ofNullable(codeProtocole);
    }

    public boolean filtreParEtat() {
        return !etats.isEmpty();
    }

    /**
     * Identifiant d'usager lorsque le terme saisi en est un.
     *
     * <p>Une comparaison exacte sur la colonne, et non une recherche textuelle sur l'identifiant
     * converti : convertir un UUID en texte dans la clause {@code where} empêche l'usage de l'index
     * et, sur PostgreSQL, échoue carrément — la conversion produit un binaire que {@code lower} ne
     * sait pas traiter. Le défaut ne se voyait pas sur la base en mémoire des tests.
     */
    public Optional<UUID> usagerExact() {
        if (terme == null) {
            return Optional.empty();
        }
        try {
            return Optional.of(UUID.fromString(terme));
        } catch (IllegalArgumentException termeQuiNEstPasUnIdentifiant) {
            return Optional.empty();
        }
    }
}
