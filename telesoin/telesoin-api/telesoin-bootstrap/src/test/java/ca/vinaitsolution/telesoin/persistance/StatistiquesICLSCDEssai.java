package ca.vinaitsolution.telesoin.persistance;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneOffset;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * Le dossier d'essai des statistiques à I-CLSC (addenda 1, Q22 et Q23; ADR-0170), écrit dans la vraie base : un
 * établissement, ses valeurs de référentiel (système source I-CLSC, services SAD et hors SAD, modes direct et indirect),
 * des usagers qui portent ou non un identifiant I-CLSC, des demandes reçues, des interventions planifiées, leurs
 * occurrences, leurs intervenants assignés, leurs services rendus et leurs corrections.
 *
 * <p>Les lignes sont écrites directement, sans passer par les cas d'utilisation : ce que l'on essaie ici, c'est la
 * lecture des statistiques ({@code SourcesICLSCJdbc}), non la saisie, qui a ses propres essais.
 */
public final class StatistiquesICLSCDEssai {

    /** Une intervention réalisée : un service SAD, un mode direct, un intervenant assigné. Chaque écart se règle. */
    public record Intervention(boolean sad, boolean directe, String assigne, String nature) {

        public static Intervention realiseeParUnAssigne() {
            return new Intervention(true, true, "inf.roy", "REALISE");
        }

        public Intervention indirecte() {
            return new Intervention(sad, false, assigne, nature);
        }

        public Intervention horsSad() {
            return new Intervention(false, directe, assigne, nature);
        }

        public Intervention sansAssigne() {
            return new Intervention(sad, directe, null, nature);
        }

        public Intervention issue(String autre) {
            return new Intervention(sad, directe, assigne, autre);
        }
    }

    private static final Instant JOUR = Instant.parse("2027-03-01T15:00:00Z");

    private final JdbcTemplate jdbc;
    private final IdentifiantEtablissement ici;
    private final UUID systeme;
    private final UUID serviceSad;
    private final UUID serviceHorsSad;
    private final UUID modeDirect;
    private final UUID modeIndirect;
    private final UUID autre;

    public StatistiquesICLSCDEssai(JdbcTemplate jdbc, IdentifiantEtablissement ici) {
        this.jdbc = jdbc;
        this.ici = ici;
        systeme = valeur("systeme-source", "ICLSC");
        serviceSad = valeur("service-offert", "SOINS_INFIRMIERS");
        serviceHorsSad = valeur("service-offert", "VACCINATION");
        attribut(serviceHorsSad, "prestationSad", "false");
        modeDirect = valeur("mode-d-intervention", "VISITE_A_DOMICILE");
        attribut(modeDirect, "direct", "true");
        modeIndirect = valeur("mode-d-intervention", "COORDINATION");
        attribut(modeIndirect, "direct", "false");
        autre = valeur("statut-de-service-rendu", "REALISE");
    }

    /** Un usager à fiche; s'il a un identifiant I-CLSC, il le porte sous le système source I-CLSC. */
    public UUID usager(String identifiantICLSC) {
        UUID usager = UUID.randomUUID();
        jdbc.update("insert into fiche_usager (usager_id, etablissement, version) values (?, ?, 1)", usager, ici.code());
        if (identifiantICLSC != null) {
            jdbc.update("insert into fiche_usager_identifiant_source (usager_id, etablissement, rang, systeme_valeur_id, "
                    + "valeur) values (?, ?, 0, ?, ?)", usager, ici.code(), systeme, identifiantICLSC);
        }
        return usager;
    }

    /** Une demande reçue, et l'événement de sa réception — ce qui, selon Q23, ne produit pas de statistique. */
    public UUID demandeRecue(UUID usager) {
        UUID demande = UUID.randomUUID();
        Timestamp recue = Timestamp.from(JOUR.minusSeconds(86_400));
        jdbc.update("insert into demande_service (identifiant, etablissement, usager_id, service_valeur_id, "
                + "provenance_valeur_id, priorite_valeur_id, objet, recue_a, equipe_id, etat, nature, version_du_cycle) "
                + "values (?, ?, ?, ?, ?, ?, 'Soins de plaie', ?, ?, 'NOUVELLE', 'NOUVELLE', 1)", demande, ici.code(),
                usager, serviceSad, autre, autre, recue, UUID.randomUUID());
        jdbc.update("insert into demande_evenement (identifiant, demande_id, rang, etablissement, usager_id, nature, "
                + "etat, nature_etat, version_du_cycle, auteur, survenue_a, consigne_a) values (?, ?, 1, ?, ?, "
                + "'RECEPTION', 'NOUVELLE', 'NOUVELLE', 1, 'essai', ?, ?)", UUID.randomUUID(), demande, ici.code(),
                usager, recue, recue);
        return demande;
    }

    /** Une intervention planifiée, son occurrence, son intervenant assigné et son service rendu (version 1). */
    public UUID intervention(UUID usager, Intervention intervention) {
        return intervention(usager, intervention, null);
    }

    /**
     * Un mode de réalisation de l'établissement (addenda 3, Q19; ADR-0233), avec son code externe — le code du cadre
     * normatif I-CLSC — s'il en a un.
     */
    public UUID modeDeRealisation(String code, String libelle, String codeExterne) {
        UUID mode = valeur("mode-de-realisation", code);
        jdbc.update("update valeur_referentiel set code_externe = ? where id = ?", codeExterne, mode);
        jdbc.update("insert into libelle_referentiel (valeur_id, langue, libelle) values (?, 'fr-CA', ?)", mode,
                libelle);
        return mode;
    }

    /** Comme {@link #intervention(UUID, Intervention)}, rendue selon le mode de réalisation dit (nul : non précisé). */
    public UUID intervention(UUID usager, Intervention intervention, UUID modeDeRealisation) {
        UUID planifiee = UUID.randomUUID();
        UUID equipe = UUID.randomUUID();
        UUID service = intervention.sad() ? serviceSad : serviceHorsSad;
        jdbc.update("insert into intervention_planifiee (identifiant, etablissement, equipe_id, usager_id, "
                + "service_valeur_id, mode_valeur_id, priorite_valeur_id, lieu, duree_minutes, fenetre_debut, "
                + "fenetre_fin, premier_jour, creee_par, creee_a) values (?, ?, ?, ?, ?, ?, ?, 'Domicile', 45, ?, ?, ?, "
                + "'essai', ?)", planifiee, ici.code(), equipe, usager, service, intervention.directe() ? modeDirect
                : modeIndirect, autre, LocalTime.of(9, 0), LocalTime.of(11, 0), LocalDate.of(2027, 3, 1),
                Timestamp.from(JOUR));
        UUID occurrence = UUID.randomUUID();
        jdbc.update("insert into occurrence_intervention (identifiant, intervention_id, etablissement, equipe_id, "
                + "usager_id, jour, debut, fin, deplacee) values (?, ?, ?, ?, ?, ?, ?, ?, false)", occurrence,
                planifiee, ici.code(), equipe, usager, LocalDate.of(2027, 3, 1), Timestamp.from(JOUR),
                Timestamp.from(JOUR.plusSeconds(2700)));
        if (intervention.assigne() != null) {
            jdbc.update("insert into participant_occurrence (identifiant, occurrence_id, etablissement, usager_id, "
                    + "intervenant, assigne_par, assigne_a) values (?, ?, ?, ?, ?, 'chef.equipe', ?)", UUID.randomUUID(),
                    occurrence, ici.code(), usager, intervention.assigne(), Timestamp.from(JOUR));
        }
        UUID rendu = UUID.randomUUID();
        jdbc.update("insert into service_rendu (identifiant, etablissement, usager_id, equipe_id, occurrence_id, "
                + "intervention_id) values (?, ?, ?, ?, ?, ?)", rendu, ici.code(), usager, equipe, occurrence, planifiee);
        version(rendu, usager, 1, intervention.nature(), service, modeDeRealisation);
        return rendu;
    }

    /** Un autre intervenant assigné à l'occurrence du service rendu : une visite à plusieurs (addenda 2, Q25). */
    public void participant(UUID rendu, String intervenant) {
        jdbc.update("insert into participant_occurrence (identifiant, occurrence_id, etablissement, usager_id, "
                + "intervenant, assigne_par, assigne_a) select ?, occurrence_id, etablissement, usager_id, ?, "
                + "'chef.equipe', ? from service_rendu where identifiant = ?", UUID.randomUUID(), intervenant,
                Timestamp.from(JOUR), rendu);
    }

    /** Le retrait d'un intervenant de l'occurrence, remplacé par un autre : il n'a pas pris part à la visite. */
    public void retrait(UUID rendu, String intervenant, String remplacant) {
        jdbc.update("insert into retrait_participant (identifiant, occurrence_id, etablissement, usager_id, "
                + "intervenant, remplacant, motif_valeur_id, retire_par, retire_a) select ?, occurrence_id, "
                + "etablissement, usager_id, ?, ?, ?, 'chef.equipe', ? from service_rendu where identifiant = ?",
                UUID.randomUUID(), intervenant, remplacant, autre, Timestamp.from(JOUR), rendu);
    }

    /** Une correction du service rendu, approuvée, refusée ou encore à décider ({@code null}). */
    public UUID correction(UUID rendu, int numero, String nature, Boolean approuvee) {
        UUID usager = jdbc.queryForObject("select usager_id from service_rendu where identifiant = ?", UUID.class, rendu);
        UUID service = jdbc.queryForObject("select service_valeur_id from service_rendu_version where service_rendu_id "
                + "= ? and numero = 1", UUID.class, rendu);
        UUID version = version(rendu, usager, numero, nature, service, null);
        if (approuvee != null) {
            jdbc.update("insert into decision_correction_service (identifiant, version_id, etablissement, usager_id, "
                    + "approuvee, decidee_par, decidee_a, motif) values (?, ?, ?, ?, ?, 'chef.equipe', ?, ?)",
                    UUID.randomUUID(), version, ici.code(), usager, approuvee, Timestamp.from(JOUR.plusSeconds(7200)),
                    approuvee ? null : "Durée déjà juste");
        }
        return version;
    }

    private UUID version(UUID rendu, UUID usager, int numero, String nature, UUID service, UUID mode) {
        UUID version = UUID.randomUUID();
        boolean realisee = "REALISE".equals(nature) || "PARTIELLEMENT_REALISE".equals(nature);
        LocalDateTime debut = LocalDateTime.ofInstant(JOUR, ZoneOffset.UTC).plusMinutes(numero);
        jdbc.update("insert into service_rendu_version (identifiant, service_rendu_id, etablissement, usager_id, "
                + "numero, statut_valeur_id, nature, service_valeur_id, debut, fin, duree_minutes, lieu, auteur, "
                + "signee_a, mecanisme, motif_correction, mode_realisation_valeur_id) values (?, ?, ?, ?, ?, ?, ?, ?, "
                + "?, ?, ?, ?, 'inf.roy', ?, 'PAR_L_INTERVENANT', ?, ?)", version, rendu, ici.code(), usager, numero,
                autre, nature, service,
                realisee ? Timestamp.valueOf(debut) : null, realisee ? Timestamp.valueOf(debut.plusMinutes(40 + numero))
                        : null, realisee ? 40 + numero : null, realisee ? "Domicile" : null,
                Timestamp.from(JOUR.plusSeconds(3600L * numero)), numero == 1 ? null : "Durée corrigée",
                realisee ? mode : null);
        return version;
    }

    private UUID valeur(String type, String code) {
        UUID id = UUID.randomUUID();
        jdbc.update("insert into valeur_referentiel (id, etablissement, type_cle, code, parent_id, ordre, actif) "
                + "values (?, ?, ?, ?, null, 0, true)", id, ici.code(), type, code);
        return id;
    }

    private void attribut(UUID valeur, String cle, String texte) {
        jdbc.update("insert into attribut_referentiel (valeur_id, cle, valeur) values (?, ?, ?)", valeur, cle, texte);
    }
}
