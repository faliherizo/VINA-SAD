package ca.vinaitsolution.telesoin.persistance;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.application.referentiel.ConsulterLesReferentiels;
import ca.vinaitsolution.telesoin.domain.analytique.Cellule;
import ca.vinaitsolution.telesoin.domain.analytique.DefinitionDeGraphique;
import ca.vinaitsolution.telesoin.domain.analytique.LecteurAnalytique;
import ca.vinaitsolution.telesoin.domain.analytique.MesureDeGraphique;
import ca.vinaitsolution.telesoin.domain.analytique.PageDeLecture;
import ca.vinaitsolution.telesoin.domain.analytique.PointAForer;
import ca.vinaitsolution.telesoin.domain.analytique.RegroupementDeGraphique;
import ca.vinaitsolution.telesoin.domain.analytique.RequeteDeGraphique;
import ca.vinaitsolution.telesoin.domain.analytique.ResultatAnalytique;
import ca.vinaitsolution.telesoin.domain.analytique.TypeDeGraphique;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.PorteeDeLecture;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.rapport.CatalogueDesDetails;
import ca.vinaitsolution.telesoin.domain.rapport.LigneDeDetail;
import ca.vinaitsolution.telesoin.domain.rapport.PortefeuilleRapport;
import ca.vinaitsolution.telesoin.domain.rapport.TypeRapport;
import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * US-618 (critère 11.2, ADR-0220) : les sources du détail des indicateurs, inscrites au catalogue par Spring, lisent la
 * vraie base — bornées à l'établissement, à la période et à la portée d'équipe reçue; le détail d'une tuile lit la vue
 * analytique réelle, usagers pseudonymisés.
 */
@DisplayName("Détail des indicateurs sur PostgreSQL (critère 11.2, US-618)")
class DetailDesIndicateursSurPostgresTest extends SurPostgresReel {

    private static final Instant MAINTENANT = Instant.now();
    private static final Instant AVANT_HIER = MAINTENANT.minus(Duration.ofDays(2));
    private static final PortefeuilleRapport PERIODE = PortefeuilleRapport.derniersJours(30, MAINTENANT);

    @Autowired private JdbcTemplate jdbc;
    @Autowired private CatalogueDesDetails details;
    @Autowired private LecteurAnalytique lecteur;
    @Autowired private ConsulterLesReferentiels referentiels;

    private static Timestamp utc(Instant instant) {
        return Timestamp.valueOf(LocalDateTime.ofInstant(instant, ZoneOffset.UTC));
    }

    private static ContexteAutorisation pilote(IdentifiantEtablissement ici) {
        return new ContexteAutorisation("pilote", ici, Set.of(), Set.of(Role.ROLE_TS_PILOTAGE), Set.of());
    }

    private List<LigneDeDetail> lire(IdentifiantEtablissement ici, TypeRapport type, Map<String, String> ligne,
                                     PorteeDeLecture portee) {
        return details.exiger(type).detail(pilote(ici), PERIODE, ligne, portee);
    }

    private static List<String> references(List<LigneDeDetail> lignes) {
        return lignes.stream().map(LigneDeDetail::reference).toList();
    }

    private void episode(IdentifiantEtablissement ici, UUID usager, UUID equipe) {
        jdbc.update("insert into episode_suivi (id, usager_id, etablissement, code_protocole, version_protocole, "
                + "equipe_id, etat, active_a) values (?, ?, ?, 'MPOC', 1, ?, 'ACTIF', ?)", UUID.randomUUID(), usager,
                ici.code(), equipe, utc(AVANT_HIER));
    }

    private UUID alerte(IdentifiantEtablissement ici, UUID equipe, String niveau, Instant generee, Instant prise) {
        UUID id = UUID.randomUUID();
        jdbc.update("insert into alerte (id, usager_id, etablissement, code_regle, niveau, parametre, version_seuils, "
                + "generee_a, etat, equipe_id, prise_en_charge_a) values (?, ?, ?, 'SPO2-BAS', ?, "
                + "'SATURATION_OXYGENE', 1, ?, 'PRISE_EN_CHARGE', ?, ?)", id, UUID.randomUUID(), ici.code(), niveau,
                utc(generee), equipe, prise == null ? null : utc(prise));
        return id;
    }

    @Test
    @DisplayName("les huit rapports offrent leur détail, inscrit une seule fois au catalogue")
    void huitSourcesInscrites() {
        assertThat(Arrays.stream(TypeRapport.values()).filter(type -> details.offert(type).isPresent()))
                .containsExactlyInAnyOrder(TypeRapport.values());
    }

    @Test
    @DisplayName("alertes : niveau, période, portée d'équipe et établissement; le délai de prise en charge en minutes")
    void alertes() {
        IdentifiantEtablissement ici = nouvelEtablissement();
        IdentifiantEtablissement ailleurs = nouvelEtablissement();
        UUID est = UUID.randomUUID();
        UUID sud = UUID.randomUUID();
        UUID chezEst = alerte(ici, est, "URGENTE", AVANT_HIER, AVANT_HIER.plus(Duration.ofMinutes(12)));
        UUID chezSud = alerte(ici, sud, "URGENTE", AVANT_HIER, null);
        UUID sansEquipe = alerte(ici, null, "URGENTE", AVANT_HIER, null);
        alerte(ici, est, "MODEREE", AVANT_HIER, null);
        alerte(ici, est, "URGENTE", MAINTENANT.minus(Duration.ofDays(60)), null);
        alerte(ailleurs, est, "URGENTE", AVANT_HIER, null);
        Map<String, String> urgente = Map.of("niveau", "URGENTE");

        assertThat(references(lire(ici, TypeRapport.ALERTES, urgente, PorteeDeLecture.toutLEtablissement())))
                .containsExactlyInAnyOrder(chezEst.toString(), chezSud.toString(), sansEquipe.toString());
        List<LigneDeDetail> limitee = lire(ici, TypeRapport.ALERTES, urgente,
                PorteeDeLecture.equipes(Set.of(new IdentifiantEquipe(est))));
        assertThat(limitee).singleElement().satisfies(ligne -> {
            assertThat(ligne.reference()).isEqualTo(chezEst.toString());
            assertThat(ligne.equipePorteuse()).contains(new IdentifiantEquipe(est));
            assertThat(ligne.valeurs()).element(3).isEqualTo("12");
        });
        assertThat(lire(ici, TypeRapport.ALERTES, urgente, PorteeDeLecture.equipes(Set.of()))).isEmpty();
    }

    @Test
    @DisplayName("adhésion et activité clinique : bornées au protocole ou au type, et à l'équipe de l'épisode")
    void adhesionEtActivite() {
        IdentifiantEtablissement ici = nouvelEtablissement();
        UUID est = UUID.randomUUID();
        UUID sud = UUID.randomUUID();
        UUID louise = UUID.randomUUID();
        UUID paul = UUID.randomUUID();
        episode(ici, louise, est);
        episode(ici, paul, sud);
        UUID attendueLouise = UUID.randomUUID();
        for (UUID[] paire : new UUID[][] {{attendueLouise, louise}, {UUID.randomUUID(), paul}}) {
            jdbc.update("insert into mesure_attendue (id, usager_id, etablissement, parametre, echeance, "
                    + "tolerance_secondes, version_protocole, statut) values (?, ?, ?, 'POIDS', ?, 3600, 1, "
                    + "'MANQUEE')", paire[0], paire[1], ici.code(), utc(AVANT_HIER));
        }
        PorteeDeLecture equipeEst = PorteeDeLecture.equipes(Set.of(new IdentifiantEquipe(est)));

        assertThat(references(lire(ici, TypeRapport.ADHESION, Map.of("code_protocole", "MPOC"),
                PorteeDeLecture.toutLEtablissement()))).hasSize(2);
        assertThat(lire(ici, TypeRapport.ADHESION, Map.of("code_protocole", "MPOC"), equipeEst)).singleElement()
                .satisfies(ligne -> {
                    assertThat(ligne.reference()).isEqualTo(attendueLouise.toString());
                    assertThat(ligne.valeurs()).containsExactly("POIDS", ligne.valeurs().get(1), "MANQUEE");
                });
        assertThat(lire(ici, TypeRapport.ADHESION, Map.of("code_protocole", "ICC"),
                PorteeDeLecture.toutLEtablissement())).isEmpty();

        UUID type = referentiels.referentiel(ici, "type-d-intervention").valeurs().getFirst().id().valeur();
        String code = referentiels.referentiel(ici, "type-d-intervention").valeurs().getFirst().code();
        UUID note = UUID.randomUUID();
        jdbc.update("insert into note_intervention (identifiant, usager_id, etablissement, type_valeur_id, resume, "
                + "duree_minutes, auteur, realisee_a, consignee_a) values (?, ?, ?, ?, 'Visite', 35, 'essai', ?, ?)",
                note, louise, ici.code(), type, utc(AVANT_HIER), utc(AVANT_HIER));
        jdbc.update("insert into note_intervention (identifiant, usager_id, etablissement, type_valeur_id, resume, "
                + "duree_minutes, auteur, realisee_a, consignee_a) values (?, ?, ?, ?, 'Visite', 20, 'essai', ?, ?)",
                UUID.randomUUID(), paul, ici.code(), type, utc(AVANT_HIER), utc(AVANT_HIER));

        assertThat(lire(ici, TypeRapport.ACTIVITE_CLINIQUE, Map.of("equipe", est.toString(), "type_intervention", code),
                equipeEst)).singleElement().satisfies(ligne -> {
                    assertThat(ligne.reference()).isEqualTo(note.toString());
                    assertThat(ligne.usagerVise()).hasValueSatisfying(usager ->
                            assertThat(usager.valeur()).isEqualTo(louise));
                    assertThat(ligne.valeurs()).element(1).isEqualTo("35");
                });
        assertThat(lire(ici, TypeRapport.ACTIVITE_CLINIQUE, Map.of("equipe", sud.toString(), "type_intervention", code),
                equipeEst)).as("l'équipe Sud est hors de la portée").isEmpty();
    }

    @Test
    @DisplayName("parc et utilisation : anonymes, cloisonnés à l'établissement")
    void parcEtUtilisation() {
        IdentifiantEtablissement ici = nouvelEtablissement();
        IdentifiantEtablissement ailleurs = nouvelEtablissement();
        String numero = "SN-" + UUID.randomUUID();
        jdbc.update("insert into appareil (numero_de_serie, etablissement, famille, modele, entre_en_parc_a, etat, "
                + "usager_courant, reattributions) values (?, ?, 'OXYMETRE', 'Oxy 3', ?, 'ATTRIBUE', ?, 2)", numero,
                ici.code(), utc(AVANT_HIER), UUID.randomUUID());
        jdbc.update("insert into appareil (numero_de_serie, etablissement, famille, modele, entre_en_parc_a, etat) "
                + "values (?, ?, 'OXYMETRE', 'Oxy 3', ?, 'ATTRIBUE')", "SN-" + UUID.randomUUID(), ailleurs.code(),
                utc(AVANT_HIER));

        assertThat(lire(ici, TypeRapport.PARC, Map.of("famille", "OXYMETRE", "etat", "ATTRIBUE"),
                PorteeDeLecture.toutLEtablissement())).singleElement().satisfies(ligne -> {
                    assertThat(ligne.usagerVise()).isEmpty();
                    assertThat(ligne.valeurs()).containsExactly(numero, "Oxy 3", ligne.valeurs().get(2), "true", "2");
                });

        UUID acte = UUID.randomUUID();
        jdbc.update("insert into journal_utilisation (id, etablissement, auteur, acte, survenu_a, duree_ms, reussi) "
                + "values (?, ?, 'essai.pilote', 'PRODUIRE_UN_RAPPORT', ?, 42, true)", acte, ici.code(),
                utc(AVANT_HIER));
        jdbc.update("insert into journal_utilisation (id, etablissement, auteur, acte, survenu_a, duree_ms, reussi) "
                + "values (?, ?, 'essai.pilote', 'PRODUIRE_UN_RAPPORT', ?, 42, true)", UUID.randomUUID(),
                ailleurs.code(), utc(AVANT_HIER));

        assertThat(lire(ici, TypeRapport.UTILISATION, Map.of("acte", "PRODUIRE_UN_RAPPORT", "clinique", "false"),
                PorteeDeLecture.toutLEtablissement())).singleElement().satisfies(ligne -> {
                    assertThat(ligne.reference()).isEqualTo(acte.toString());
                    assertThat(ligne.usagerVise()).isEmpty();
                    assertThat(ligne.valeurs()).element(1).isEqualTo("essai.pilote");
                });
    }

    @Test
    @DisplayName("le détail d'une tuile lit la vue réelle : son seul établissement, ce groupe, usagers pseudonymisés")
    void detailDUneTuilePseudonymise() {
        IdentifiantEtablissement ici = nouvelEtablissement();
        IdentifiantEtablissement ailleurs = nouvelEtablissement();
        UUID louise = UUID.randomUUID();
        for (Object[] demande : new Object[][] {{ici, louise, "RECUE"}, {ici, UUID.randomUUID(), "ANALYSEE"},
                {ailleurs, UUID.randomUUID(), "RECUE"}}) {
            IdentifiantEtablissement ou = (IdentifiantEtablissement) demande[0];
            jdbc.update("insert into demande_service (identifiant, etablissement, usager_id, service_valeur_id, "
                    + "provenance_valeur_id, priorite_valeur_id, objet, recue_a, equipe_id, etat, nature, "
                    + "version_du_cycle) values (?, ?, ?, ?, ?, ?, 'Soins de plaie', ?, ?, ?, 'NOUVELLE', 1)",
                    UUID.randomUUID(), ou.code(), demande[1], valeur(ou, "service-offert"),
                    valeur(ou, "provenance-de-demande"), valeur(ou, "priorite-de-demande"), utc(AVANT_HIER),
                    UUID.randomUUID(), demande[2]);
        }
        RequeteDeGraphique parEtat = lecteur.catalogue().validerGraphique(new DefinitionDeGraphique("demandes",
                TypeDeGraphique.BARRES, MesureDeGraphique.compte(), RegroupementDeGraphique.parValeur("etat"),
                List.of()));

        ResultatAnalytique lu = lecteur.lire(ici, new PointAForer("RECUE", false, false).detailDans(parEtat),
                PageDeLecture.premieres(500));

        assertThat(lu.lignes()).singleElement().satisfies(ligne -> {
            assertThat(ligne.get(lu.entetes().indexOf("etablissement"))).isEqualTo(new Cellule.Texte(ici.code()));
            assertThat(ligne.get(lu.entetes().indexOf("etat"))).isEqualTo(new Cellule.Texte("RECUE"));
            Cellule usager = ligne.get(lu.entetes().indexOf("usager"));
            assertThat(usager).isInstanceOf(Cellule.Texte.class);
            assertThat(((Cellule.Texte) usager).valeur()).hasSize(64).doesNotContain(louise.toString());
        });
    }

    private UUID valeur(IdentifiantEtablissement ici, String type) {
        return referentiels.referentiel(ici, type).valeurs().getFirst().id().valeur();
    }
}
