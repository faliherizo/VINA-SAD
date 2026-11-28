package ca.vinaitsolution.telesoin.domain.partage;

/**
 * Preuve qu'un usager est inscrit dans l'établissement de la session : ce qu'une écriture au dossier
 * doit tenir avant de rattacher une ligne à cet usager (C-2026-006, ADR-0155).
 *
 * <p>Le constructeur est privé : la seule manière d'obtenir la preuve est de la demander au registre
 * des inscriptions. L'usager et l'établissement d'une écriture se lisent sur elle, et non sur la
 * commande — sans quoi un compte de l'établissement B rattacherait une ligne de B à un usager de A,
 * que la sécurité au niveau des lignes cacherait ensuite à tous.
 */
public final class UsagerInscrit {

    private final IdentifiantUsager usager;
    private final IdentifiantEtablissement etablissement;

    private UsagerInscrit(IdentifiantUsager usager, IdentifiantEtablissement etablissement) {
        this.usager = usager;
        this.etablissement = etablissement;
    }

    /**
     * La preuve, ou le refus {@link UsagerHorsDeLEtablissement} : refus par défaut, sur un usager
     * absent comme sur un usager d'un autre établissement, sans distinguer les deux.
     */
    public static UsagerInscrit exiger(ContexteAutorisation contexte, IdentifiantUsager usager,
                                       InscriptionsDesUsagers inscriptions) {
        if (usager == null || !inscriptions.estInscrit(contexte, usager)) {
            throw new UsagerHorsDeLEtablissement();
        }
        return new UsagerInscrit(usager, contexte.etablissement());
    }

    public IdentifiantUsager usager() {
        return usager;
    }

    public IdentifiantEtablissement etablissement() {
        return etablissement;
    }
}
