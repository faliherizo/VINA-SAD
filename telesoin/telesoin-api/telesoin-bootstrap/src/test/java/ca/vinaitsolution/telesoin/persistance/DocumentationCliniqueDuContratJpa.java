package ca.vinaitsolution.telesoin.persistance;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.ModeCollecte;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Ce dont les contrats du lot h-2 (documentation clinique; US-609-h2, ADR-0229) ont besoin autour des dépôts essayés :
 * usagers au registre, épisodes confiés à une équipe, versions de formulaires et fiches remplies, écrits comme une
 * migration, par le fil de l'essai. Les instants sont à la seconde : les deux SGBD les rendent à l'identique.
 */
public interface DocumentationCliniqueDuContratJpa extends BaseDuContratJpa {

    Instant MAINTENANT = Instant.parse("2026-11-02T13:00:00Z");

    /** Le contexte de cette personne dans cet établissement. */
    static ContexteAutorisation par(String personne, IdentifiantEtablissement etablissement) {
        return new ContexteAutorisation(personne, etablissement, Set.of(), Set.of());
    }

    /** Le contexte d'une personne quelconque de cet établissement. */
    static ContexteAutorisation dans(IdentifiantEtablissement etablissement) {
        return par("essai.contrat", etablissement);
    }

    /** Un instant du contrat, à tant de minutes de {@link #MAINTENANT}. */
    static Instant a(int minutes) {
        return MAINTENANT.plusSeconds(60L * minutes);
    }

    private static LocalDateTime enBase(Instant instant) {
        return LocalDateTime.ofInstant(instant, ZoneOffset.UTC);
    }

    /** Un usager inscrit au registre de cet établissement. */
    default IdentifiantUsager usagerAuRegistre(IdentifiantEtablissement ici, String prenom, String nom) {
        UUID usager = UUID.randomUUID();
        jdbcDeLApplication().update("insert into usager (identifiant, etablissement, nam, nom, prenom, date_naissance, "
                        + "source, creee_a, creee_par) values (?, ?, ?, ?, ?, ?, 'SAISIE_MANUELLE', ?, 'essai.contrat')",
                dialecte().versBase(usager), ici.code(), "H2" + usager.toString().substring(0, 8).toUpperCase(), nom,
                prenom, LocalDate.of(1940, 1, 1), enBase(MAINTENANT));
        return new IdentifiantUsager(usager);
    }

    /** Un épisode de suivi de cet usager, dans cet état, confié à cette équipe. */
    default void episode(IdentifiantEtablissement ici, IdentifiantUsager usager, UUID equipe, String etat) {
        jdbcDeLApplication().update("insert into episode_suivi (id, usager_id, etablissement, equipe_id, etat, active_a) "
                        + "values (?, ?, ?, ?, ?, ?)", dialecte().versBase(UUID.randomUUID()),
                dialecte().versBase(usager.valeur()), ici.code(), dialecte().versBase(equipe), etat,
                enBase(MAINTENANT));
    }

    /**
     * Une version d'un formulaire, propre à cet établissement, ou commune s'il est {@code null}. Elle n'entre en vigueur
     * qu'en 2099 : le catalogue que lisent les autres essais n'en est pas changé.
     */
    default void versionDeFormulaire(String code, int numero, String titre, IdentifiantEtablissement etablissement) {
        jdbcDeLApplication().update("insert into questionnaire_version (id, code, numero_version, titre, "
                        + "entree_en_vigueur, etablissement, destination) values (?, ?, ?, ?, ?, ?, 'INTERVENANT')",
                dialecte().versBase(UUID.randomUUID()), code, numero, titre,
                LocalDateTime.of(2099, 1, 1, 0, 0), etablissement == null ? null : etablissement.code());
    }

    /** Une fiche remplie de ce formulaire pour cet usager. */
    default UUID fiche(IdentifiantEtablissement ici, IdentifiantUsager usager, String code, int minutes) {
        UUID fiche = UUID.randomUUID();
        jdbcDeLApplication().update("insert into reponse_questionnaire (id, usager_id, etablissement, "
                        + "code_questionnaire, numero_version, repondue_a, auteur, mode_collecte) "
                        + "values (?, ?, ?, ?, 1, ?, 'essai.contrat', ?)", dialecte().versBase(fiche),
                dialecte().versBase(usager.valeur()), ici.code(), code, enBase(a(minutes)),
                ModeCollecte.SAISIE_INTERVENANT.name());
        return fiche;
    }

    /** Le nombre de lignes d'une table qui portent cet identifiant, lu sous le fil de l'essai. */
    default long lignes(String table, String colonne, UUID identifiant) {
        Long compte = jdbcDeLApplication().queryForObject("select count(*) from " + table + " where " + colonne
                + " = ?", Long.class, dialecte().versBase(identifiant));
        return compte == null ? 0 : compte;
    }

    /** Une réponse d'une ligne, pour les saisies du contrat. */
    static Map<String, String> reponse(String code, String valeur) {
        return Map.of(code, valeur);
    }
}
