package ca.vinaitsolution.telesoin.persistance;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.PorteeDeLecture;
import ca.vinaitsolution.telesoin.domain.rapport.DemandeEnAttente;
import ca.vinaitsolution.telesoin.domain.rapport.DemandeEnAttente.Regroupement;
import ca.vinaitsolution.telesoin.domain.rapport.FaitsDesDemandesEnAttente;
import ca.vinaitsolution.telesoin.domain.rapport.LigneDeDetail;
import ca.vinaitsolution.telesoin.domain.rapport.PortefeuilleRapport;
import ca.vinaitsolution.telesoin.domain.rapport.SourceDuDetail;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.infrastructure.persistance.DelaisDesDemandesJpa;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Contrat des lectures des rapports et des indicateurs portées en JPA au lot h-10 (US-609-h10, ADR-0229) — détail des
 * huit rapports à la source, lignes du rapport des délais, faits de l'attente d'un premier service —, joué sur chaque
 * SGBD, chaque lecture sous la portée de l'établissement qu'elle vise : les mêmes données donnent, au caractère près,
 * les mêmes lignes, les mêmes moyennes, médianes et percentiles arrondis, le même ordre (égalités d'instant comprises)
 * sur PostgreSQL et sur SQL Server; rien d'un autre établissement n'y entre.
 */
public interface ContratDesRapportsEtDesIndicateurs extends BaseDuContratJpa {

    /** Fin de la période lue, à la microseconde : la précision des deux SGBD. */
    Instant FIN = Instant.parse("2026-12-13T15:00:00.123456Z");
    Instant DEBUT = FIN.minus(Duration.ofDays(30));
    PortefeuilleRapport PERIODE = new PortefeuilleRapport(DEBUT, FIN, null, null);
    Instant PENDANT = DEBUT.plus(Duration.ofDays(10));

    SourceDuDetail detailDeLActiviteClinique();

    SourceDuDetail detailDeLAdhesion();

    SourceDuDetail detailDeLUtilisation();

    SourceDuDetail detailDesAlertes();

    SourceDuDetail detailDuParc();

    SourceDuDetail detailDesDelaisDesDemandes();

    DelaisDesDemandesJpa delaisDesDemandes();

    FaitsDesDemandesEnAttente faitsDesDemandesEnAttente();

    private static LocalDateTime enBase(Instant instant) {
        return instant == null ? null : LocalDateTime.ofInstant(instant, ZoneOffset.UTC);
    }

    private Object id(UUID valeur) {
        return dialecte().versBase(valeur);
    }

    private List<LigneDeDetail> detail(SourceDuDetail source, IdentifiantEtablissement ici, Map<String, String> ligne,
                                       PorteeDeLecture portee) {
        return sousLaPortee(SourceDuDetail.class, source).detail(ContexteAutorisation.systeme(ici), PERIODE, ligne,
                portee);
    }

    private static List<String> references(List<LigneDeDetail> lignes) {
        return lignes.stream().map(LigneDeDetail::reference).toList();
    }

    private static PorteeDeLecture equipes(UUID... equipes) {
        return PorteeDeLecture.equipes(Set.of(equipes).stream().map(IdentifiantEquipe::new)
                .collect(java.util.stream.Collectors.toSet()));
    }

    /**
     * Deux identifiants rangés à l'inverse l'un de l'autre selon l'ordre natif de chaque SGBD : le premier est le plus
     * petit en texte, le plus grand pour SQL Server, qui compare d'abord le dernier groupe d'un {@code uniqueidentifier}.
     */
    private static List<UUID> egalesAInverser() {
        String milieu = UUID.randomUUID().toString().substring(8, 23);
        String tete = UUID.randomUUID().toString().substring(1, 8);
        return List.of(UUID.fromString("0" + tete + milieu + "-ffffffffffff"),
                UUID.fromString("f" + tete + milieu + "-000000000000"));
    }

    private void libelle(IdentifiantValeur valeur, String langue, String libelle) {
        jdbcDeLApplication().update("insert into libelle_referentiel (valeur_id, langue, libelle) values (?, ?, ?)",
                id(valeur.valeur()), langue, libelle);
    }

    private String code(IdentifiantValeur valeur) {
        return jdbcDeLApplication().queryForObject("select code from valeur_referentiel where id = ?", String.class,
                id(valeur.valeur()));
    }

    private void episode(IdentifiantEtablissement ici, UUID usager, UUID equipe, String protocole) {
        jdbcDeLApplication().update("insert into episode_suivi (id, usager_id, etablissement, code_protocole, "
                        + "version_protocole, equipe_id, etat, active_a) values (?, ?, ?, ?, ?, ?, 'ACTIF', ?)",
                id(UUID.randomUUID()), id(usager), ici.code(), protocole, protocole == null ? null : 1,
                equipe == null ? null : id(equipe), enBase(DEBUT.minus(Duration.ofDays(90))));
    }

    private void alerte(IdentifiantEtablissement ici, UUID alerte, UUID equipe, String niveau, Instant generee,
                        Instant prise) {
        jdbcDeLApplication().update("insert into alerte (id, usager_id, etablissement, code_regle, niveau, parametre, "
                        + "version_seuils, generee_a, etat, equipe_id, prise_en_charge_a, faux_positif) values (?, ?, ?, "
                        + "'SPO2-BAS', ?, 'SATURATION_OXYGENE', 1, ?, ?, ?, ?, ?)", id(alerte), id(UUID.randomUUID()),
                ici.code(), niveau, enBase(generee), prise == null ? "GENEREE" : "PRISE_EN_CHARGE",
                equipe == null ? null : id(equipe), enBase(prise), Boolean.FALSE);
    }

    @Test
    @DisplayName("alertes : niveau, période, portée d'équipe et établissement; délai en minutes; égalités départagées "
            + "à l'identique")
    default void detailDesAlertesBorne() {
        IdentifiantEtablissement ici = etablissementNeuf();
        IdentifiantEtablissement ailleurs = etablissementNeuf();
        UUID est = UUID.randomUUID();
        UUID sud = UUID.randomUUID();
        Instant generee = PENDANT.plusMillis(1);
        UUID chezEst = UUID.randomUUID();
        alerte(ici, chezEst, est, "URGENTE", generee, generee.plus(Duration.ofSeconds(12 * 60 + 59)));
        List<UUID> egales = egalesAInverser();
        alerte(ici, egales.get(1), sud, "URGENTE", PENDANT, null);
        alerte(ici, egales.get(0), null, "URGENTE", PENDANT, null);
        alerte(ici, UUID.randomUUID(), est, "MODEREE", PENDANT, null);
        alerte(ici, UUID.randomUUID(), est, "URGENTE", DEBUT.minusSeconds(1), null);
        alerte(ici, UUID.randomUUID(), est, "URGENTE", FIN, null);
        UUID voisine = UUID.randomUUID();
        alerte(ailleurs, voisine, est, "URGENTE", PENDANT, null);
        Map<String, String> urgente = Map.of("niveau", "URGENTE");

        assertThat(references(detail(detailDesAlertes(), ici, urgente, PorteeDeLecture.toutLEtablissement())))
                .containsExactly(egales.get(0).toString(), egales.get(1).toString(), chezEst.toString());
        assertThat(detail(detailDesAlertes(), ici, urgente, equipes(est))).singleElement().satisfies(ligne -> {
            assertThat(ligne.reference()).isEqualTo(chezEst.toString());
            assertThat(ligne.equipePorteuse()).contains(new IdentifiantEquipe(est));
            assertThat(ligne.valeurs()).containsExactly(generee.toString(), "PRISE_EN_CHARGE",
                    generee.plus(Duration.ofSeconds(779)).toString(), "12", "false");
        });
        assertThat(detail(detailDesAlertes(), ici, urgente, PorteeDeLecture.toutLEtablissement()).getFirst().valeurs())
                .containsExactly(PENDANT.toString(), "GENEREE", "", "", "false");
        assertThat(detail(detailDesAlertes(), ici, Map.of("niveau", "INVENTE"), PorteeDeLecture.toutLEtablissement()))
                .isEmpty();
        assertThat(references(detail(detailDesAlertes(), ailleurs, urgente, PorteeDeLecture.toutLEtablissement())))
                .containsExactly(voisine.toString());
    }

    @Test
    @DisplayName("adhésion et activité clinique : bornées au protocole ou au type, et à l'équipe de l'épisode, écrite "
            + "dans l'une ou l'autre casse; « SANS_EQUIPE » vise les épisodes sans équipe")
    default void adhesionEtActiviteClinique() {
        IdentifiantEtablissement ici = etablissementNeuf();
        IdentifiantEtablissement ailleurs = etablissementNeuf();
        UUID est = UUID.randomUUID();
        UUID louise = UUID.randomUUID();
        UUID paul = UUID.randomUUID();
        UUID rose = UUID.randomUUID();
        episode(ici, louise, est, "MPOC");
        episode(ici, paul, UUID.randomUUID(), "MPOC");
        episode(ici, rose, null, null);
        episode(ailleurs, louise, est, "MPOC");
        UUID attendue = UUID.randomUUID();
        for (Object[] occurrence : new Object[][] {{ici, attendue, louise, PENDANT}, {ici, UUID.randomUUID(), paul,
                PENDANT.plusSeconds(1)}, {ici, UUID.randomUUID(), rose, PENDANT}, {ici, UUID.randomUUID(), louise,
                DEBUT.minusSeconds(1)}, {ailleurs, UUID.randomUUID(), louise, PENDANT}}) {
            jdbcDeLApplication().update("insert into mesure_attendue (id, usager_id, etablissement, parametre, echeance, "
                            + "tolerance_secondes, version_protocole, statut) values (?, ?, ?, 'POIDS', ?, 3600, 1, "
                            + "'NON_PRISE')", id((UUID) occurrence[1]), id((UUID) occurrence[2]),
                    ((IdentifiantEtablissement) occurrence[0]).code(), enBase((Instant) occurrence[3]));
        }

        assertThat(detail(detailDeLAdhesion(), ici, Map.of("code_protocole", "MPOC"),
                PorteeDeLecture.toutLEtablissement())).hasSize(2);
        assertThat(detail(detailDeLAdhesion(), ici, Map.of("code_protocole", "MPOC"), equipes(est))).containsExactly(
                new LigneDeDetail(attendue.toString(), new IdentifiantUsager(louise), new IdentifiantEquipe(est),
                        List.of("POIDS", PENDANT.toString(), "NON_PRISE")));
        assertThat(detail(detailDeLAdhesion(), ici, Map.of("code_protocole", ""), PorteeDeLecture.toutLEtablissement()))
                .as("un épisode sans protocole compte sous le protocole vide").singleElement()
                .satisfies(ligne -> assertThat(ligne.usagerVise()).contains(new IdentifiantUsager(rose)));

        IdentifiantValeur type = valeurDeReferentiel(ici, "type-d-intervention", null);
        UUID visite = UUID.randomUUID();
        UUID chezRose = UUID.randomUUID();
        for (Object[] note : new Object[][] {{visite, louise, 35}, {chezRose, rose, 20},
                {UUID.randomUUID(), paul, 15}}) {
            jdbcDeLApplication().update("insert into note_intervention (identifiant, usager_id, etablissement, "
                            + "type_valeur_id, resume, duree_minutes, auteur, realisee_a, consignee_a) values (?, ?, ?, ?, "
                            + "'Visite', ?, 'essai', ?, ?)", id((UUID) note[0]), id((UUID) note[1]), ici.code(),
                    id(type.valeur()), note[2], enBase(PENDANT), enBase(PENDANT));
        }
        String codeDuType = code(type);
        LigneDeDetail attenduChezLouise = new LigneDeDetail(visite.toString(), new IdentifiantUsager(louise),
                new IdentifiantEquipe(est), List.of(PENDANT.toString(), "35"));

        assertThat(detail(detailDeLActiviteClinique(), ici, Map.of("equipe", est.toString(),
                "type_intervention", codeDuType), equipes(est))).containsExactly(attenduChezLouise);
        assertThat(detail(detailDeLActiviteClinique(), ici, Map.of("equipe",
                est.toString().toUpperCase(Locale.ROOT), "type_intervention", codeDuType),
                PorteeDeLecture.toutLEtablissement())).as("équipe écrite comme SQL Server l'écrit")
                .containsExactly(attenduChezLouise);
        assertThat(detail(detailDeLActiviteClinique(), ici, Map.of("equipe", "SANS_EQUIPE",
                "type_intervention", codeDuType), PorteeDeLecture.toutLEtablissement())).containsExactly(
                new LigneDeDetail(chezRose.toString(), new IdentifiantUsager(rose), null,
                        List.of(PENDANT.toString(), "20")));
        assertThat(detail(detailDeLActiviteClinique(), ici, Map.of("equipe", "SANS_EQUIPE",
                "type_intervention", codeDuType), equipes(est))).as("sans équipe : hors d'une portée limitée").isEmpty();
        assertThat(detail(detailDeLActiviteClinique(), ailleurs, Map.of("equipe", est.toString(),
                "type_intervention", codeDuType), PorteeDeLecture.toutLEtablissement())).isEmpty();
    }

    @Test
    @DisplayName("parc et utilisation : anonymes, ordonnés, cloisonnés à l'établissement")
    default void parcEtUtilisation() {
        IdentifiantEtablissement ici = etablissementNeuf();
        IdentifiantEtablissement ailleurs = etablissementNeuf();
        String marque = UUID.randomUUID().toString().substring(0, 8).toUpperCase(Locale.ROOT);
        Object[][] appareils = {{"SN-" + marque + "-B", ici, "Oxy 3", UUID.randomUUID(), 2},
                {"SN-" + marque + "-A", ici, null, null, 0}, {"SN-" + marque + "-C", ailleurs, "Oxy 3", null, 0}};
        for (Object[] appareil : appareils) {
            jdbcDeLApplication().update("insert into appareil (numero_de_serie, etablissement, famille, modele, "
                            + "entre_en_parc_a, etat, usager_courant, reattributions) values (?, ?, 'OXYMETRE', ?, ?, "
                            + "'ATTRIBUE', ?, ?)", appareil[0], ((IdentifiantEtablissement) appareil[1]).code(),
                    appareil[2], enBase(PENDANT), appareil[3] == null ? null : id((UUID) appareil[3]), appareil[4]);
        }

        assertThat(detail(detailDuParc(), ici, Map.of("famille", "OXYMETRE", "etat", "ATTRIBUE"),
                PorteeDeLecture.toutLEtablissement())).containsExactly(
                LigneDeDetail.anonyme("SN-" + marque + "-A", List.of("SN-" + marque + "-A", "", PENDANT.toString(),
                        "false", "0")),
                LigneDeDetail.anonyme("SN-" + marque + "-B", List.of("SN-" + marque + "-B", "Oxy 3",
                        PENDANT.toString(), "true", "2")));
        assertThat(detail(detailDuParc(), ici, Map.of("famille", "OXYMETRE", "etat", "EN_STOCK"),
                PorteeDeLecture.toutLEtablissement())).isEmpty();

        List<UUID> egales = egalesAInverser();
        for (Object[] acte : new Object[][] {{egales.get(1), ici, Boolean.TRUE, "web"},
                {egales.get(0), ici, Boolean.FALSE, null}, {UUID.randomUUID(), ailleurs, Boolean.TRUE, null}}) {
            jdbcDeLApplication().update("insert into journal_utilisation (id, etablissement, auteur, acte, survenu_a, "
                            + "duree_ms, reussi, provenance) values (?, ?, 'essai.pilote', 'PRODUIRE_RAPPORT', ?, 42, ?, "
                            + "?)", id((UUID) acte[0]), ((IdentifiantEtablissement) acte[1]).code(), enBase(PENDANT),
                    acte[2], acte[3]);
        }

        assertThat(detail(detailDeLUtilisation(), ici, Map.of("acte", "PRODUIRE_RAPPORT", "clinique", "false"),
                PorteeDeLecture.equipes(Set.of()))).as("le journal ne se borne pas aux équipes").containsExactly(
                LigneDeDetail.anonyme(egales.get(0).toString(), List.of(PENDANT.toString(), "essai.pilote", "false",
                        "42", "")),
                LigneDeDetail.anonyme(egales.get(1).toString(), List.of(PENDANT.toString(), "essai.pilote", "true",
                        "42", "web")));
    }

    /** Une demande reçue à cet instant, dans ce service, ce territoire et cette équipe. */
    private UUID demande(IdentifiantEtablissement ici, Valeurs v, Recue recue) {
        UUID demande = UUID.randomUUID();
        jdbcDeLApplication().update("insert into demande_service (identifiant, etablissement, usager_id, "
                        + "service_valeur_id, programme_valeur_id, code_territoire, provenance_valeur_id, "
                        + "priorite_valeur_id, objet, recue_a, equipe_id, etat, nature, version_du_cycle) values (?, ?, ?, "
                        + "?, ?, ?, ?, ?, 'Soins de plaie', ?, ?, 'RECUE', 'NOUVELLE', 1)", id(demande), ici.code(),
                id(recue.usager()), id(recue.service().valeur()),
                recue.programme() == null ? null : id(recue.programme().valeur()), recue.territoire(),
                id(v.provenance().valeur()), id(v.reguliere().valeur()), enBase(recue.a()), id(recue.equipe()));
        return demande;
    }

    /** Un événement de l'historique de la demande, à son rang. */
    private void evenement(IdentifiantEtablissement ici, UUID demande, int rang, Evenement evenement) {
        jdbcDeLApplication().update("insert into demande_evenement (identifiant, demande_id, rang, etablissement, "
                        + "usager_id, nature, etat, nature_etat, transition, version_du_cycle, avant, apres, motif, auteur, "
                        + "survenue_a, consigne_a) values (?, ?, ?, ?, ?, ?, 'X', ?, ?, 1, ?, ?, null, 'essai', ?, ?)",
                id(UUID.randomUUID()), id(demande), rang, ici.code(), id(UUID.randomUUID()), evenement.nature(),
                evenement.natureEtat(), "TRANSITION".equals(evenement.nature()) ? "PASSER" : null, evenement.avant(),
                evenement.apres(), enBase(evenement.a()), enBase(evenement.a()));
    }

    /** Les valeurs de référentiel communes d'un établissement. */
    record Valeurs(IdentifiantValeur provenance, IdentifiantValeur reguliere, IdentifiantValeur urgente) {
    }

    record Recue(UUID usager, IdentifiantValeur service, IdentifiantValeur programme, String territoire, UUID equipe,
                 Instant a) {
    }

    record Evenement(String nature, String natureEtat, String avant, String apres, Instant a) {

        static Evenement de(String nature, String natureEtat, Instant a) {
            return new Evenement(nature, natureEtat, null, null, a);
        }
    }

    private Valeurs valeurs(IdentifiantEtablissement ici) {
        return new Valeurs(valeurDeReferentiel(ici, "provenance-de-demande", null),
                valeurDeReferentiel(ici, "priorite-de-demande", 2), valeurDeReferentiel(ici, "priorite-de-demande", 1));
    }

    private static Instant heures(Instant depuis, double heures) {
        return depuis.plus(Duration.ofSeconds(Math.round(heures * 3600)));
    }

    @Test
    @DisplayName("délais des demandes : premiers jalons, moyenne, médiane et percentiles arrondis à l'identique; "
            + "groupes en ordre alphabétique français; territoire et établissement bornés")
    default void delaisDesDemandesAgreges() {
        IdentifiantEtablissement ici = etablissementNeuf();
        IdentifiantEtablissement ailleurs = etablissementNeuf();
        Valeurs v = valeurs(ici);
        Valeurs voisines = valeurs(ailleurs);
        IdentifiantValeur evaluation = valeurDeReferentiel(ici, "service-offert", null);
        libelle(evaluation, "fr-CA", "Évaluation");
        libelle(evaluation, "en-CA", "Assessment");
        IdentifiantValeur aide = valeurDeReferentiel(ici, "service-offert", null);
        libelle(aide, "fr-CA", "aide à domicile");
        IdentifiantValeur sansFrancais = valeurDeReferentiel(ici, "service-offert", null);
        libelle(sansFrancais, "en-CA", "Home care");
        String codeSansFrancais = code(sansFrancais);
        UUID est = UUID.randomUUID();
        Instant r1 = PENDANT;
        Instant r2 = PENDANT.plus(Duration.ofHours(1));
        UUID d1 = demande(ici, v, new Recue(UUID.randomUUID(), evaluation, null, "T1", est, r1));
        evenement(ici, d1, 1, Evenement.de("ASSIGNATION", "NOUVELLE", heures(r1, 1)));
        evenement(ici, d1, 2, new Evenement("ASSIGNATION", "NOUVELLE", null, "intervenant.a", heures(r1, 2)));
        evenement(ici, d1, 3, Evenement.de("TRANSITION", "EN_ATTENTE", heures(r1, 2.5)));
        evenement(ici, d1, 4, Evenement.de("TRANSITION", "EN_COURS", heures(r1, 3)));
        evenement(ici, d1, 5, Evenement.de("PREMIERE_INTERVENTION", "EN_COURS", heures(r1, 5)));
        evenement(ici, d1, 6, new Evenement("ASSIGNATION", "EN_COURS", null, "intervenant.b", heures(r1, 10)));
        UUID d2 = demande(ici, v, new Recue(UUID.randomUUID(), evaluation, null, "T1", UUID.randomUUID(), r2));
        evenement(ici, d2, 1, new Evenement("ASSIGNATION", "NOUVELLE", null, "intervenant.c", heures(r2, 4.5)));
        evenement(ici, d2, 2, Evenement.de("TRANSITION", "EN_COURS", heures(r2, 0.75)));
        demande(ici, v, new Recue(UUID.randomUUID(), aide, null, null, est, r1));
        UUID d4 = demande(ici, v, new Recue(UUID.randomUUID(), sansFrancais, null, "T2", est, r2));
        evenement(ici, d4, 1, Evenement.de("PREMIERE_INTERVENTION", "EN_COURS", heures(r2, 1.5)));
        UUID horsPeriode = demande(ici, v, new Recue(UUID.randomUUID(), evaluation, null, "T1", est,
                DEBUT.minusSeconds(1)));
        evenement(ici, horsPeriode, 1, new Evenement("ASSIGNATION", "NOUVELLE", null, "x", heures(DEBUT, 100)));
        IdentifiantValeur voisin = valeurDeReferentiel(ailleurs, "service-offert", null);
        libelle(voisin, "fr-CA", "Évaluation");
        UUID chezLeVoisin = demande(ailleurs, voisines, new Recue(UUID.randomUUID(), voisin, null, "T1", est, r1));
        evenement(ailleurs, chezLeVoisin, 1, new Evenement("ASSIGNATION", "NOUVELLE", null, "x", heures(r1, 9)));

        List<List<String>> lignes = sous(ici, () -> delaisDesDemandes().lignes(ici.code(), PERIODE));

        assertThat(lignes).containsExactly(
                List.of("aide à domicile", "", "RECEPTION_ASSIGNATION", "0", "0", "0", "0", "0"),
                List.of("aide à domicile", "", "RECEPTION_PREMIERE_INTERVENTION", "0", "0", "0", "0", "0"),
                List.of("aide à domicile", "", "RECEPTION_PRISE_EN_CHARGE", "0", "0", "0", "0", "0"),
                List.of(codeSansFrancais, "T2", "RECEPTION_ASSIGNATION", "0", "0", "0", "0", "0"),
                List.of(codeSansFrancais, "T2", "RECEPTION_PREMIERE_INTERVENTION", "1", "1.5", "1.5", "1.5", "1.5"),
                List.of(codeSansFrancais, "T2", "RECEPTION_PRISE_EN_CHARGE", "0", "0", "0", "0", "0"),
                List.of("Évaluation", "T1", "RECEPTION_ASSIGNATION", "2", "3.3", "3.3", "3.9", "4.3"),
                List.of("Évaluation", "T1", "RECEPTION_PREMIERE_INTERVENTION", "1", "5.0", "5.0", "5.0", "5.0"),
                List.of("Évaluation", "T1", "RECEPTION_PRISE_EN_CHARGE", "2", "1.9", "1.9", "2.4", "2.8"));
        assertThat(sous(ici, () -> delaisDesDemandes().lignes(ici.code(), new PortefeuilleRapport(DEBUT, FIN, "t2",
                null)))).extracting(ligne -> ligne.get(0)).containsOnly(codeSansFrancais);
        assertThat(sous(ailleurs, () -> delaisDesDemandes().lignes(ailleurs.code(), PERIODE)))
                .first().isEqualTo(List.of("Évaluation", "T1", "RECEPTION_ASSIGNATION", "1", "9.0", "9.0", "9.0",
                        "9.0"));

        Map<String, String> assignationEvaluation = Map.of("service", "Évaluation", "territoire", "T1",
                "intervalle", "RECEPTION_ASSIGNATION");
        assertThat(detail(detailDesDelaisDesDemandes(), ici, assignationEvaluation, PorteeDeLecture.toutLEtablissement()))
                .extracting(LigneDeDetail::reference, LigneDeDetail::valeurs).containsExactly(
                        org.assertj.core.groups.Tuple.tuple(d1.toString(), List.of(r1.toString(),
                                heures(r1, 2).toString(), "2.0")),
                        org.assertj.core.groups.Tuple.tuple(d2.toString(), List.of(r2.toString(),
                                heures(r2, 4.5).toString(), "4.5")));
        assertThat(references(detail(detailDesDelaisDesDemandes(), ici, assignationEvaluation, equipes(est))))
                .containsExactly(d1.toString());
        assertThat(references(detail(detailDesDelaisDesDemandes(), ici, Map.of("service", "Évaluation",
                "territoire", "T1", "intervalle", "RECEPTION_PRISE_EN_CHARGE"), PorteeDeLecture.toutLEtablissement())))
                .containsExactly(d1.toString(), d2.toString());
        assertThat(detail(detailDesDelaisDesDemandes(), ici, Map.of("service", codeSansFrancais, "territoire", "T2",
                "intervalle", "RECEPTION_PREMIERE_INTERVENTION"), PorteeDeLecture.toutLEtablissement()))
                .singleElement().satisfies(ligne -> assertThat(ligne.valeurs()).element(2).isEqualTo("1.5"));
        assertThat(detail(detailDesDelaisDesDemandes(), ici, Map.of("service", "aide à domicile", "territoire", "",
                "intervalle", "RECEPTION_ASSIGNATION"), PorteeDeLecture.toutLEtablissement())).isEmpty();
        assertThat(sousLaPortee(SourceDuDetail.class, detailDesDelaisDesDemandes()).detail(
                ContexteAutorisation.systeme(ici), new PortefeuilleRapport(DEBUT, FIN, "T2", null),
                assignationEvaluation, PorteeDeLecture.toutLEtablissement())).as("hors du territoire du portefeuille")
                .isEmpty();
    }

    @Test
    @DisplayName("faits de l'attente : en attente au début de la période, priorité à sa fin résolue à l'identique, "
            + "inscription en cours, libellés français; territoire et établissement bornés")
    default void faitsDeLAttente() {
        IdentifiantEtablissement ici = etablissementNeuf();
        IdentifiantEtablissement ailleurs = etablissementNeuf();
        Valeurs v = valeurs(ici);
        libelle(v.urgente(), "fr-CA", "Urgente");
        IdentifiantValeur soins = valeurDeReferentiel(ici, "service-offert", null);
        libelle(soins, "fr-CA", "Soins infirmiers");
        IdentifiantValeur sad = valeurDeReferentiel(ici, "programme", null);
        libelle(sad, "fr-CA", "Soutien à domicile");
        String codeReguliere = code(v.reguliere());
        UUID est = UUID.randomUUID();
        Instant avantLaPeriode = DEBUT.minus(Duration.ofDays(5));
        UUID marie = UUID.randomUUID();
        UUID m1 = demande(ici, v, new Recue(marie, soins, sad, "T1", est, avantLaPeriode));
        evenement(ici, m1, 1, new Evenement("PRIORISATION", "NOUVELLE", v.reguliere().valeur().toString(),
                v.urgente().valeur().toString(), PENDANT));
        evenement(ici, m1, 2, new Evenement("PRIORISATION", "NOUVELLE", v.provenance().valeur().toString(),
                v.reguliere().valeur().toString(), FIN));
        jdbcDeLApplication().update("insert into liste_attente_inscription (identifiant, demande_id, etablissement, "
                        + "usager_id, service_valeur_id, equipe_id, priorite_valeur_id, inscrite_a, inscrite_par) values "
                        + "(?, ?, ?, ?, ?, ?, ?, ?, 'essai')", id(UUID.randomUUID()), id(m1), ici.code(), id(marie),
                id(soins.valeur()), id(est), id(v.urgente().valeur()), enBase(avantLaPeriode));
        UUID luc = UUID.randomUUID();
        UUID m2 = demande(ici, v, new Recue(luc, soins, null, "T2", est, PENDANT));
        Instant servie = PENDANT.plus(Duration.ofDays(2));
        evenement(ici, m2, 1, Evenement.de("PREMIERE_INTERVENTION", "EN_COURS", servie));
        evenement(ici, m2, 2, new Evenement("PRIORISATION", "EN_COURS", v.urgente().valeur().toString(),
                v.provenance().valeur().toString(), FIN.plusSeconds(60)));
        jdbcDeLApplication().update("insert into liste_attente_inscription (identifiant, demande_id, etablissement, "
                        + "usager_id, service_valeur_id, equipe_id, priorite_valeur_id, inscrite_a, inscrite_par, sortie_a, "
                        + "sortie_par, motif_sortie) values (?, ?, ?, ?, ?, ?, ?, ?, 'essai', ?, 'essai', 'Servie')",
                id(UUID.randomUUID()), id(m2), ici.code(), id(luc), id(soins.valeur()), id(est),
                id(v.urgente().valeur()), enBase(PENDANT), enBase(servie));
        UUID dejaServie = demande(ici, v, new Recue(UUID.randomUUID(), soins, null, "T1", est, avantLaPeriode));
        evenement(ici, dejaServie, 1, Evenement.de("PREMIERE_INTERVENTION", "EN_COURS", DEBUT.minusSeconds(1)));
        evenement(ici, dejaServie, 2, Evenement.de("PREMIERE_INTERVENTION", "EN_COURS", PENDANT));
        UUID closeAvant = demande(ici, v, new Recue(UUID.randomUUID(), soins, null, "T1", est, avantLaPeriode));
        evenement(ici, closeAvant, 1, Evenement.de("TRANSITION", "FERMEE", DEBUT.minusSeconds(1)));
        UUID rose = UUID.randomUUID();
        Instant fermee = PENDANT.plus(Duration.ofDays(3));
        UUID m5 = demande(ici, v, new Recue(rose, soins, null, null, est, avantLaPeriode.plusSeconds(1)));
        evenement(ici, m5, 1, Evenement.de("TRANSITION", "EN_COURS", DEBUT.minusSeconds(10)));
        evenement(ici, m5, 2, Evenement.de("TRANSITION", "REFUSEE", fermee));
        demande(ici, v, new Recue(UUID.randomUUID(), soins, null, "T1", est, FIN));
        UUID prioriteInconnue = demande(ici, v, new Recue(UUID.randomUUID(), soins, null, "T1", est, PENDANT));
        evenement(ici, prioriteInconnue, 1, new Evenement("PRIORISATION", "NOUVELLE", null,
                UUID.randomUUID().toString(), PENDANT.plusSeconds(1)));
        Valeurs voisines = valeurs(ailleurs);
        demande(ailleurs, voisines, new Recue(UUID.randomUUID(), valeurDeReferentiel(ailleurs, "service-offert", null),
                null, "T1", est, avantLaPeriode));

        Regroupement soinsInfirmiers = new Regroupement(soins, "Soins infirmiers");
        DemandeEnAttente attendueM1 = new DemandeEnAttente(m1, new IdentifiantUsager(marie), new IdentifiantEquipe(est),
                new Regroupement(sad, "Soutien à domicile"), soinsInfirmiers, new Regroupement(v.urgente(), "Urgente"),
                avantLaPeriode, null, null, true);
        DemandeEnAttente attendueM5 = new DemandeEnAttente(m5, new IdentifiantUsager(rose), new IdentifiantEquipe(est),
                new Regroupement(null, ""), soinsInfirmiers, new Regroupement(v.reguliere(), codeReguliere),
                avantLaPeriode.plusSeconds(1), null, fermee, false);
        DemandeEnAttente attendueM2 = new DemandeEnAttente(m2, new IdentifiantUsager(luc), new IdentifiantEquipe(est),
                new Regroupement(null, ""), soinsInfirmiers, new Regroupement(v.urgente(), "Urgente"), PENDANT,
                servie, null, false);
        FaitsDesDemandesEnAttente faits = sousLaPortee(FaitsDesDemandesEnAttente.class, faitsDesDemandesEnAttente());

        assertThat(faits.faits(ContexteAutorisation.systeme(ici), PERIODE))
                .containsExactly(attendueM1, attendueM5, attendueM2);
        assertThat(faits.faits(ContexteAutorisation.systeme(ici), new PortefeuilleRapport(DEBUT, FIN, "T1", null)))
                .containsExactly(attendueM1);
        assertThat(faits.faits(ContexteAutorisation.systeme(ici), new PortefeuilleRapport(DEBUT, FIN, "T9", null)))
                .isEmpty();
        assertThat(faits.faits(ContexteAutorisation.systeme(ailleurs), PERIODE)).singleElement()
                .satisfies(fait -> assertThat(fait.priorite().valeur()).isEqualTo(voisines.reguliere()));
    }
}
