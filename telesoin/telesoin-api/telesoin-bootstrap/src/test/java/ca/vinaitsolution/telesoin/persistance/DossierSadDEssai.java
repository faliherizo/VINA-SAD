package ca.vinaitsolution.telesoin.persistance;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * Un dossier SAD complet pour les vues analytiques élargies (US-619, ADR-0222, Liquibase 266) : demande, plan en deux
 * versions, deux évaluations du RSIPA, une note rectifiée avec addenda, une orientation vers un partenaire, le mandat
 * qui en naît, deux autorisations d'heures dont l'une remplace l'autre.
 *
 * <p>Chaque texte libre, chaque compte et le nom du partenaire portent des marques reconnaissables (nom, NAM, mot
 * « secret ») : un essai vérifie qu'aucune ne sort par une vue, ni aucun identifiant brut de {@link Dossier}.
 * Les insertions passent par SQL, comme les autres semences d'essai : les vues sont l'objet, non les cas d'utilisation.
 */
public final class DossierSadDEssai {

    /** Le nom, le NAM et le mot qu'aucune vue ne doit laisser sortir. */
    public static final List<String> MARQUES_IDENTIFIANTES = List.of("Tremblay", "Louise", "TREL40112599", "secret");

    private static final LocalDateTime LE = LocalDateTime.of(2026, 11, 20, 14, 0);

    private DossierSadDEssai() {
    }

    /** Les identifiants bruts du dossier, qu'aucune vue ne doit montrer. */
    public record Dossier(UUID usager, UUID demande, UUID plan, UUID evaluation, UUID note, UUID orientation,
                          UUID mandat, UUID partenaire, UUID autorisation, UUID remplacante) {

        public List<UUID> identifiantsBruts() {
            return List.of(usager, demande, plan, evaluation, note, orientation, mandat, partenaire, autorisation,
                    remplacante);
        }
    }

    /** Peuple un dossier SAD complet pour cet usager, dans cet établissement. */
    public static Dossier peupler(JdbcTemplate jdbc, IdentifiantEtablissement etablissement, UUID usager) {
        String ici = etablissement.code();
        UUID service = valeur(jdbc, ici, "service-offert", "Aide à domicile");
        UUID demande = demande(jdbc, ici, usager, service);
        UUID plan = plan(jdbc, ici, usager, demande);
        UUID evaluation = evaluations(jdbc, ici, usager);
        UUID note = notes(jdbc, ici, usager, service);
        UUID partenaire = partenaire(jdbc, ici);
        UUID orientation = orientation(jdbc, ici, usager, demande, partenaire);
        UUID mandat = mandat(jdbc, ici, new UUID[] {usager, demande, partenaire, orientation, service});
        UUID autorisation = autorisation(jdbc, ici, usager, service);
        return new Dossier(usager, demande, plan, evaluation, note, orientation, mandat, partenaire, autorisation,
                remplacante(jdbc, ici, usager, service, autorisation));
    }

    private static UUID demande(JdbcTemplate jdbc, String ici, UUID usager, UUID service) {
        UUID demande = UUID.randomUUID();
        jdbc.update("insert into demande_service (identifiant, etablissement, usager_id, service_valeur_id, "
                        + "provenance_valeur_id, priorite_valeur_id, objet, recue_a, equipe_id, etat, nature, "
                        + "version_du_cycle) values (?, ?, ?, ?, ?, ?, ?, ?, ?, 'RECUE', 'NOUVELLE', 1)", demande, ici,
                usager, service, valeur(jdbc, ici, "provenance-de-demande", "Hôpital"),
                valeur(jdbc, ici, "priorite-de-demande", "Urgente"), "Louise Tremblay, secret de demande", LE,
                UUID.randomUUID());
        return demande;
    }

    private static UUID plan(JdbcTemplate jdbc, String ici, UUID usager, UUID demande) {
        UUID plan = UUID.randomUUID();
        jdbc.update("insert into plan_intervention (identifiant, etablissement, usager_id, type_valeur_id, titre, "
                        + "demande_service_id) values (?, ?, ?, ?, ?, ?)", plan, ici, usager,
                valeur(jdbc, ici, "type-de-plan", "Plan d'intervention interdisciplinaire"),
                "Plan de Louise Tremblay (secret)", demande);
        UUID premiere = version(jdbc, ici, usager, plan, 1, null);
        element(jdbc, premiere, ici, usager, 1, UUID.randomUUID(), "ACTIF");
        UUID seconde = version(jdbc, ici, usager, plan, 2, "Révision demandée par Louise Tremblay");
        UUID atteint = UUID.randomUUID();
        element(jdbc, seconde, ici, usager, 1, atteint, "ATTEINT");
        element(jdbc, seconde, ici, usager, 2, UUID.randomUUID(), "CESSE");
        element(jdbc, seconde, ici, usager, 3, UUID.randomUUID(), "ACTIF");
        jdbc.update("insert into plan_intervention_responsable (version_id, etablissement, usager_id, element_cle, rang, "
                + "nature, reference, libelle) values (?, ?, ?, ?, 1, 'PARTENAIRE', null, ?)", seconde, ici, usager,
                atteint, "Résidence Tremblay (secret)");
        return plan;
    }

    private static UUID version(JdbcTemplate jdbc, String ici, UUID usager, UUID plan, int numero, String motif) {
        UUID version = UUID.randomUUID();
        jdbc.update("insert into plan_intervention_version (identifiant, plan_id, etablissement, usager_id, numero, "
                        + "en_vigueur_le, auteur, enregistree_a, motif) values (?, ?, ?, ?, ?, ?, ?, ?, ?)", version, plan,
                ici, usager, numero, LocalDate.of(2026, 11, 20 + numero), "louise.tremblay", LE.plusDays(numero), motif);
        return version;
    }

    private static void element(JdbcTemplate jdbc, UUID version, String ici, UUID usager, int rang, UUID cle,
                                String etat) {
        jdbc.update("insert into plan_intervention_element (version_id, etablissement, usager_id, rang, element_cle, "
                        + "problematique, objectif, moyens, resultat_atteint, etat, motif_cessation) "
                        + "values (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)", version, ici, usager, rang, cle,
                "Louise Tremblay chute (secret)", "Marcher seule, Louise", "Physiothérapie chez Tremblay",
                "ATTEINT".equals(etat) ? "Louise marche (secret)" : null, etat,
                "CESSE".equals(etat) ? "Arrêt demandé par Louise Tremblay" : null);
    }

    private static UUID evaluations(JdbcTemplate jdbc, String ici, UUID usager) {
        evaluation(jdbc, ici, usager, LocalDate.of(2026, 3, 1), 6);
        return evaluation(jdbc, ici, usager, LocalDate.of(2026, 9, 1), 9);
    }

    private static UUID evaluation(JdbcTemplate jdbc, String ici, UUID usager, LocalDate le, int profil) {
        UUID evaluation = UUID.randomUUID();
        jdbc.update("insert into evaluation_rsipa (identifiant, etablissement, usager_id, evaluee_le, profil_iso_smaf, "
                        + "score_smaf, type_evaluation, numero_evaluation, sommaire_oemc, empreinte, nom_du_fichier, "
                        + "empreinte_du_fichier, ligne, version_du_format, importee_par, importee_le) "
                        + "values (?, ?, ?, ?, ?, -32.5, 'Réévaluation', ?, ?, ?, ?, ?, 2, 0, ?, ?)", evaluation, ici,
                usager, le, profil, "RSIPA-TREL40112599", "Louise Tremblay vit seule (secret)", empreinte(),
                "rsipa-tremblay.csv", empreinte(), "louise.tremblay", LE);
        return evaluation;
    }

    private static UUID notes(JdbcTemplate jdbc, String ici, UUID usager, UUID service) {
        UUID type = valeur(jdbc, ici, "type-d-intervention", "Suivi à domicile");
        UUID originale = UUID.randomUUID();
        jdbc.update("insert into note_intervention (identifiant, usager_id, etablissement, resume, duree_minutes, "
                        + "auteur, realisee_a, consignee_a, type_valeur_id, service_valeur_id) values (?, ?, ?, ?, 45, ?, ?, "
                        + "?, ?, ?)", originale, usager, ici, "Louise Tremblay, NAM TREL40112599 (secret)",
                "louise.tremblay", LE, LE.plusMinutes(90), type, service);
        jdbc.update("insert into note_intervention (identifiant, usager_id, etablissement, resume, duree_minutes, "
                        + "note_rectifiee, motif_rectification, auteur, realisee_a, consignee_a, type_valeur_id) "
                        + "values (?, ?, ?, ?, 45, ?, ?, ?, ?, ?, ?)", UUID.randomUUID(), usager, ici,
                "Correction pour Louise (secret)", originale, "Erreur sur Tremblay", "louise.tremblay", LE,
                LE.plusHours(26), type);
        jdbc.update("insert into note_intervention_addenda (identifiant, etablissement, usager_id, note_id, texte, auteur, "
                        + "consigne_a) values (?, ?, ?, ?, ?, ?, ?)", UUID.randomUUID(), ici, usager, originale,
                "Addenda : Louise Tremblay (secret)", "louise.tremblay", LE.plusHours(3));
        return originale;
    }

    private static UUID partenaire(JdbcTemplate jdbc, String ici) {
        UUID partenaire = UUID.randomUUID();
        jdbc.update("insert into partenaire (identifiant, etablissement, inscrit_par, inscrit_le) values (?, ?, ?, ?)",
                partenaire, ici, "louise.tremblay", LE);
        jdbc.update("insert into partenaire_version (identifiant, partenaire_id, etablissement, numero, nom, "
                        + "type_valeur_id, telephone, statut, auteur, inscrite_le) values (?, ?, ?, 1, ?, ?, ?, 'ACTIF', ?, ?)",
                UUID.randomUUID(), partenaire, ici, "Coopérative Tremblay (secret)",
                valeur(jdbc, ici, "type-de-partenaire", "Entreprise d'économie sociale"), "418-555-0101",
                "louise.tremblay", LE);
        return partenaire;
    }

    private static UUID orientation(JdbcTemplate jdbc, String ici, UUID usager, UUID demande, UUID partenaire) {
        UUID orientation = UUID.randomUUID();
        jdbc.update("insert into demande_orientation (identifiant, demande_id, etablissement, usager_id, equipe_emettrice, "
                        + "destinataire_type, destinataire_partenaire, motif, proposee_par, proposee_a, statut, "
                        + "repondue_par, repondue_a) values (?, ?, ?, ?, ?, 'PARTENAIRE', ?, ?, ?, ?, 'ACCEPTEE', ?, ?)",
                orientation, demande, ici, usager, UUID.randomUUID(), partenaire, "Louise Tremblay a besoin (secret)",
                "louise.tremblay", LE, "louise.tremblay", LE.plusHours(6));
        jdbc.update("insert into demande_orientation_commentaire (identifiant, orientation_id, etablissement, usager_id, "
                        + "auteur, ecrit_a, texte) values (?, ?, ?, ?, ?, ?, ?)", UUID.randomUUID(), orientation, ici,
                usager, "louise.tremblay", LE.plusHours(1), "Appeler Louise Tremblay (secret)");
        return orientation;
    }

    /** @param cles usager, demande, partenaire, orientation et service, dans cet ordre */
    private static UUID mandat(JdbcTemplate jdbc, String ici, UUID[] cles) {
        UUID entente = UUID.randomUUID();
        jdbc.update("insert into entente_partenaire (identifiant, partenaire_id, etablissement, reference, debut, "
                        + "inscrite_par, inscrite_le) values (?, ?, ?, ?, ?, ?, ?)", entente, cles[2], ici,
                "ENT-TREL40112599", LocalDate.of(2026, 1, 1), "louise.tremblay", LE);
        UUID mandat = UUID.randomUUID();
        jdbc.update("insert into mandat_partenaire (identifiant, etablissement, partenaire_id, entente_id, orientation_id, "
                        + "demande_id, usager_id, equipe_id, service_valeur_id, accepte_par, confie_le, termine_par, "
                        + "termine_le, motif_fin) values (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)", mandat, ici,
                cles[2], entente, cles[3], cles[1], cles[0], UUID.randomUUID(), cles[4], "louise.tremblay",
                LE.plusHours(6), "louise.tremblay", LE.plusHours(6).plusDays(30), "Louise Tremblay déménage (secret)");
        return mandat;
    }

    private static UUID autorisation(JdbcTemplate jdbc, String ici, UUID usager, UUID service) {
        UUID autorisation = UUID.randomUUID();
        jdbc.update("insert into heures_autorisees (identifiant, etablissement, usager_id, heures, periodicite, "
                        + "service_valeur_id, besoins, valide_du, decidee_le, reference_decision, inscrite_par, inscrite_le) "
                        + "values (?, ?, ?, 52, 'MOIS', ?, ?, ?, ?, ?, ?, ?)", autorisation, ici, usager, service,
                "Bain de Louise Tremblay (secret)", LocalDate.of(2020, 1, 1), LocalDate.of(2019, 12, 15),
                "DEC-TREL40112599", "louise.tremblay", LE);
        return autorisation;
    }

    private static UUID remplacante(JdbcTemplate jdbc, String ici, UUID usager, UUID service, UUID remplacee) {
        UUID remplacante = UUID.randomUUID();
        jdbc.update("insert into heures_autorisees (identifiant, etablissement, usager_id, heures, periodicite, "
                        + "service_valeur_id, besoins, valide_du, decidee_le, remplace_id, inscrite_par, inscrite_le) "
                        + "values (?, ?, ?, 10, 'SEMAINE', ?, ?, ?, ?, ?, ?, ?)", remplacante, ici, usager, service,
                "Repas de Louise (secret)", LocalDate.of(2020, 6, 1), LocalDate.of(2020, 5, 15), remplacee,
                "louise.tremblay", LE.plusDays(1));
        return remplacante;
    }

    /** Une valeur de référentiel propre à l'essai, avec son libellé français. */
    private static UUID valeur(JdbcTemplate jdbc, String ici, String type, String libelle) {
        UUID valeur = UUID.randomUUID();
        jdbc.update("insert into valeur_referentiel (id, etablissement, type_cle, code, parent_id, ordre, actif) "
                + "values (?, ?, ?, ?, null, 99, true)", valeur, ici, type, "ESSAI-" + valeur.toString().substring(0, 8));
        jdbc.update("insert into libelle_referentiel (valeur_id, langue, libelle) values (?, 'fr-CA', ?)", valeur, libelle);
        return valeur;
    }

    private static String empreinte() {
        return (UUID.randomUUID().toString() + UUID.randomUUID()).replace("-", "");
    }
}
