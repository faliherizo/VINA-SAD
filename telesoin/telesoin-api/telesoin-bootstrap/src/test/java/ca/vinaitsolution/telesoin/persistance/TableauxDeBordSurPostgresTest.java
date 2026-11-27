package ca.vinaitsolution.telesoin.persistance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.application.referentiel.ConsulterLesReferentiels;
import ca.vinaitsolution.telesoin.domain.analytique.AgregatDeMesure;
import ca.vinaitsolution.telesoin.domain.analytique.AgregateurAnalytique;
import ca.vinaitsolution.telesoin.domain.analytique.CatalogueAnalytique;
import ca.vinaitsolution.telesoin.domain.analytique.Cellule;
import ca.vinaitsolution.telesoin.domain.analytique.DefinitionDeGraphique;
import ca.vinaitsolution.telesoin.domain.analytique.DefinitionDeRapport;
import ca.vinaitsolution.telesoin.domain.analytique.DepotTableauxDeBord;
import ca.vinaitsolution.telesoin.domain.analytique.GranulariteDeRegroupement;
import ca.vinaitsolution.telesoin.domain.analytique.LecteurAnalytique;
import ca.vinaitsolution.telesoin.domain.analytique.MesureDeGraphique;
import ca.vinaitsolution.telesoin.domain.analytique.PointDeGraphique;
import ca.vinaitsolution.telesoin.domain.analytique.RegroupementDeGraphique;
import ca.vinaitsolution.telesoin.domain.analytique.TableauDeBord;
import ca.vinaitsolution.telesoin.domain.analytique.TuileDeTableau;
import ca.vinaitsolution.telesoin.domain.analytique.TypeDeGraphique;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.rapport.OperateurDeFiltre;
import ca.vinaitsolution.telesoin.domain.rapport.PorteeDuPartage;
import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * Critère 11.3 (ADR-0139, Liquibase 188) : les graphiques des tableaux de bord agrègent les vues analytiques
 * réelles, sous l'établissement de la session, et les tableaux se rangent dans une table cloisonnée.
 */
@DisplayName("Tableaux de bord graphiques sur PostgreSQL (critère 11.3; Liquibase 188)")
class TableauxDeBordSurPostgresTest extends SurPostgresReel {

    @Autowired private JdbcTemplate jdbc;
    @Autowired private ConsulterLesReferentiels referentiels;
    @Autowired private LecteurAnalytique lecteur;
    @Autowired private AgregateurAnalytique agregateur;
    @Autowired private DepotTableauxDeBord tableaux;

    private UUID valeur(IdentifiantEtablissement ici, String type) {
        return referentiels.referentiel(ici, type).valeurs().getFirst().id().valeur();
    }

    private void demande(IdentifiantEtablissement ici, String etat, String recue, int minutes) {
        Instant instant = Instant.parse(recue);
        jdbc.update("insert into demande_service (identifiant, etablissement, usager_id, service_valeur_id, "
                        + "provenance_valeur_id, priorite_valeur_id, objet, recue_a, equipe_id, etat, nature, "
                        + "version_du_cycle, premiere_intervention_a) values (?, ?, ?, ?, ?, ?, 'Soins de plaie', ?, ?, "
                        + "?, 'NOUVELLE', 1, ?)", UUID.randomUUID(), ici.code(), UUID.randomUUID(),
                valeur(ici, "service-offert"), valeur(ici, "provenance-de-demande"),
                valeur(ici, "priorite-de-demande"), utc(instant), UUID.randomUUID(), etat,
                utc(instant.plusSeconds(60L * minutes)));
    }

    private static Timestamp utc(Instant instant) {
        return Timestamp.valueOf(LocalDateTime.ofInstant(instant, ZoneOffset.UTC));
    }

    private List<PointDeGraphique> agreger(IdentifiantEtablissement ici, TypeDeGraphique type,
                                           MesureDeGraphique mesure, RegroupementDeGraphique regroupement,
                                           DefinitionDeRapport.Filtre... filtres) {
        CatalogueAnalytique catalogue = lecteur.catalogue();
        return agregateur.agreger(ici, catalogue.validerGraphique(new DefinitionDeGraphique("demandes", type, mesure,
                regroupement, List.of(filtres))));
    }

    @Test
    @DisplayName("barres, lignes par mois et indicateur ne comptent que l'établissement de la session")
    void agregationsCloisonnees() {
        IdentifiantEtablissement ici = nouvelEtablissement();
        IdentifiantEtablissement ailleurs = nouvelEtablissement();
        demande(ici, "RECUE", "2026-10-03T14:00:00Z", 60);
        demande(ici, "RECUE", "2026-11-20T23:30:00Z", 180);
        demande(ici, "ANALYSEE", "2026-11-21T14:00:00Z", 300);
        demande(ailleurs, "RECUE", "2026-11-20T14:00:00Z", 60);
        demande(ailleurs, "FERMEE", "2026-11-20T14:00:00Z", 60);

        assertThat(agreger(ici, TypeDeGraphique.BARRES, MesureDeGraphique.compte(),
                RegroupementDeGraphique.parValeur("etat"))).containsExactly(
                PointDeGraphique.de(new Cellule.Texte("ANALYSEE"), BigDecimal.ONE),
                PointDeGraphique.de(new Cellule.Texte("RECUE"), BigDecimal.TWO));
        assertThat(agreger(ici, TypeDeGraphique.LIGNES, new MesureDeGraphique(AgregatDeMesure.MOYENNE,
                "heures_avant_premiere_intervention"), new RegroupementDeGraphique("recue_a",
                GranulariteDeRegroupement.MOIS))).extracting(PointDeGraphique::etiquette,
                point -> point.nombre().orElseThrow().stripTrailingZeros()).containsExactly(
                org.assertj.core.groups.Tuple.tuple(new Cellule.Jour(LocalDate.parse("2026-10-01")), BigDecimal.ONE),
                org.assertj.core.groups.Tuple.tuple(new Cellule.Jour(LocalDate.parse("2026-11-01")),
                        BigDecimal.valueOf(4)));
        assertThat(agreger(ici, TypeDeGraphique.BARRES, MesureDeGraphique.compte(),
                new RegroupementDeGraphique("recue_a", GranulariteDeRegroupement.JOUR),
                new DefinitionDeRapport.Filtre("recue_a", OperateurDeFiltre.AU_MOINS, "2026-11-01")))
                .extracting(PointDeGraphique::etiquette).containsExactly(new Cellule.Jour(LocalDate.parse("2026-11-20")),
                        new Cellule.Jour(LocalDate.parse("2026-11-21")));
        assertThat(agreger(ici, TypeDeGraphique.INDICATEUR, new MesureDeGraphique(AgregatDeMesure.MAXIMUM,
                "heures_avant_premiere_intervention"), null)).singleElement()
                .satisfies(point -> assertThat(point.nombre().orElseThrow()).isEqualByComparingTo("5"));
        assertThat(agreger(ailleurs, TypeDeGraphique.INDICATEUR, MesureDeGraphique.compte(), null)).singleElement()
                .satisfies(point -> assertThat(point.nombre()).contains(BigDecimal.TWO));
    }

    @Test
    @DisplayName("un filtre hostile reste une valeur liée; une moyenne sur aucune ligne est vide, un compte vaut zéro")
    void filtresLiesEtVides() {
        IdentifiantEtablissement ici = nouvelEtablissement();
        demande(ici, "RECUE", "2026-11-20T14:00:00Z", 60);
        DefinitionDeRapport.Filtre hostile = new DefinitionDeRapport.Filtre("etat", OperateurDeFiltre.CONTIENT,
                "x'); delete from demande_service; --");
        assertThat(agreger(ici, TypeDeGraphique.INDICATEUR, MesureDeGraphique.compte(), null, hostile))
                .singleElement().satisfies(point -> assertThat(point.nombre()).contains(BigDecimal.ZERO));
        assertThat(agreger(ici, TypeDeGraphique.INDICATEUR, new MesureDeGraphique(AgregatDeMesure.MOYENNE,
                "heures_avant_premiere_intervention"), null, hostile)).singleElement()
                .satisfies(point -> assertThat(point.nombre()).isEmpty());
        assertThat(jdbc.queryForObject("select count(*) from demande_service where etablissement = ?", Integer.class,
                ici.code())).isEqualTo(1);
    }

    @Test
    @DisplayName("un tableau se range, se relit à l'identique, se partage, et ne se voit que dans son établissement")
    void depot() {
        IdentifiantEtablissement ici = nouvelEtablissement();
        IdentifiantEtablissement ailleurs = nouvelEtablissement();
        Instant maintenant = Instant.parse("2026-11-26T14:00:00Z");
        List<TuileDeTableau> tuiles = List.of(
                new TuileDeTableau("Demandes par état", new DefinitionDeGraphique("demandes", TypeDeGraphique.ANNEAU,
                        MesureDeGraphique.compte(), RegroupementDeGraphique.parValeur("etat"), List.of())),
                new TuileDeTableau("Délai moyen par mois", new DefinitionDeGraphique("demandes",
                        TypeDeGraphique.LIGNES, new MesureDeGraphique(AgregatDeMesure.MOYENNE,
                        "heures_avant_premiere_intervention"), new RegroupementDeGraphique("recue_a",
                        GranulariteDeRegroupement.MOIS), List.of(new DefinitionDeRapport.Filtre("etat",
                        OperateurDeFiltre.EGAL, "RECUE")))));
        TableauDeBord tableau = TableauDeBord.nouveau(UUID.randomUUID(), ici, "louise",
                new TableauDeBord.Contenu("Suivi", tuiles, PorteeDuPartage.PERSONNELLE), maintenant);
        tableaux.enregistrer(tableau);
        assertThat(tableaux.tableau(ici, tableau.identifiant())).contains(tableau);
        assertThat(tableaux.tableau(ailleurs, tableau.identifiant())).isEmpty();
        assertThat(tableaux.visibles(ici, "marc")).isEmpty();
        assertThat(tableaux.nomPris(ici, "louise", "Suivi", null)).isTrue();
        assertThat(tableaux.nomPris(ici, "louise", "Suivi", tableau.identifiant())).isFalse();
        assertThat(tableaux.nomPris(ici, "marc", "Suivi", null)).isFalse();

        TableauDeBord partage = tableau.modifier("louise", new TableauDeBord.Contenu("Suivi partagé", tuiles,
                PorteeDuPartage.ETABLISSEMENT), maintenant.plusSeconds(60));
        tableaux.enregistrer(partage);
        assertThat(tableaux.visibles(ici, "marc")).containsExactly(partage);
        assertThat(tableaux.visibles(ailleurs, "marc")).isEmpty();
        tableaux.supprimer(ailleurs, tableau.identifiant());
        assertThat(tableaux.tableau(ici, tableau.identifiant())).isPresent();
        tableaux.supprimer(ici, tableau.identifiant());
        assertThat(tableaux.visibles(ici, "louise")).isEmpty();
    }

    @Test
    @DisplayName("des tuiles abîmées en base sont signalées, jamais relues à moitié")
    void tuilesIllisibles() {
        IdentifiantEtablissement ici = nouvelEtablissement();
        UUID abime = UUID.randomUUID();
        jdbc.update("insert into tableau_de_bord (identifiant, etablissement, proprietaire, nom, tuiles, partage, "
                + "cree_a, modifie_a) values (?, ?, 'louise', 'Abîmé', '{pas du json', 'PERSONNELLE', now(), now())",
                abime, ici.code());
        assertThatThrownBy(() -> tableaux.tableau(ici, abime)).hasMessageContaining("illisibles en base");
    }
}
