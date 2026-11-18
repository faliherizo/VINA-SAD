package ca.vinaitsolution.telesoin.persistance;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.application.referentiel.ConsulterLesReferentiels;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.domain.referentiel.ValeurDeReferentiel;
import ca.vinaitsolution.telesoin.domain.sante.AllergieOuIntolerance;
import ca.vinaitsolution.telesoin.domain.sante.Consultation;
import ca.vinaitsolution.telesoin.domain.sante.LigneDeMedication;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * FONC-T03 — la migration 059 sur la vraie base : les sources de la médication, catégories et
 * criticités d'allergie et niveaux d'urgence de la démonstration sont rattachés à la valeur de leur
 * établissement, sans perte, et chaque valeur semée porte les attributs qui reproduisent le
 * comportement des énumérations (ADR-0004).
 */
@DisplayName("Listes du dossier de santé en référentiels, sur PostgreSQL (Liquibase 059)")
class ListesDuDossierSurPostgresTest extends SurPostgresReel {

    private static final IdentifiantEtablissement CAPITALE = new IdentifiantEtablissement("SQ-CN");
    private static final IdentifiantEtablissement ABITIBI = new IdentifiantEtablissement("SQ-AT");

    @Autowired private JdbcTemplate base;
    @Autowired private ConsulterLesReferentiels referentiels;

    private ValeurDeReferentiel lue(IdentifiantEtablissement etablissement, String type, UUID id) {
        return referentiels.resolveur(etablissement, type).apply(new IdentifiantValeur(id));
    }

    private UUID colonne(String sql, String identifiant) {
        return base.queryForObject(sql, UUID.class, UUID.fromString(identifiant));
    }

    @Test
    @DisplayName("les allergies de démonstration gardent leur catégorie et leur criticité, avec leurs attributs")
    void allergiesRattachees() {
        UUID categorie = colonne("select categorie_valeur_id from sante_allergie where identifiant = ?",
                "b1000001-0000-4000-8000-000000000001");
        UUID criticite = colonne("select criticite_valeur_id from sante_allergie where identifiant = ?",
                "b1000001-0000-4000-8000-000000000001");

        ValeurDeReferentiel medicament = lue(CAPITALE, AllergieOuIntolerance.REFERENTIEL_DE_LA_CATEGORIE, categorie);
        ValeurDeReferentiel fatale = lue(CAPITALE, AllergieOuIntolerance.REFERENTIEL_DE_LA_CRITICITE, criticite);
        assertThat(medicament.code()).isEqualTo("MEDICAMENT");
        assertThat(medicament.attributVrai(AllergieOuIntolerance.EST_MEDICAMENTEUSE)).isTrue();
        assertThat(fatale.code()).isEqualTo("POTENTIELLEMENT_FATALE");
        assertThat(fatale.libelles().francais()).isEqualTo("Potentiellement fatale");
        assertThat(fatale.libelles().anglais()).isEqualTo("Potentially fatal");
        assertThat(AllergieOuIntolerance.gravite(fatale)).isEqualTo(4);
        assertThat(fatale.attributVrai(AllergieOuIntolerance.EXIGE_LA_REACTION)).isTrue();

        UUID aliment = colonne("select categorie_valeur_id from sante_allergie where identifiant = ?",
                "b1000002-0000-4000-8000-000000000002");
        assertThat(lue(CAPITALE, AllergieOuIntolerance.REFERENTIEL_DE_LA_CATEGORIE, aliment)
                .attributVrai(AllergieOuIntolerance.EST_MEDICAMENTEUSE)).isFalse();
    }

    @Test
    @DisplayName("la médication de démonstration garde sa source, rattachée dans son propre établissement")
    void medicationRattachee() {
        UUID capitale = colonne("select source_valeur_id from sante_medication where identifiant = ?",
                "c1000001-0000-4000-8000-000000000001");
        UUID abitibi = colonne("select source_valeur_id from sante_medication where identifiant = ?",
                "c2000001-0000-4000-8000-000000000001");

        assertThat(capitale).isNotEqualTo(abitibi);
        ValeurDeReferentiel prescription = lue(ABITIBI, LigneDeMedication.REFERENTIEL_DE_LA_SOURCE, abitibi);
        assertThat(prescription.code()).isEqualTo("PRESCRIPTION");
        assertThat(prescription.etablissement()).isEqualTo(ABITIBI);
        assertThat(prescription.attributVrai(LigneDeMedication.EXIGE_UN_PRESCRIPTEUR)).isTrue();
    }

    @Test
    @DisplayName("les consultations closes gardent leur niveau d'urgence; une consultation en cours n'en a pas")
    void consultationsRattachees() {
        UUID sous24h = colonne("select niveau_urgence_valeur_id from sante_consultation where identifiant = ?",
                "d1000001-0000-4000-8000-000000000001");
        UUID aucune = colonne("select niveau_urgence_valeur_id from sante_consultation where identifiant = ?",
                "d2000001-0000-4000-8000-000000000001");

        ValeurDeReferentiel niveau = lue(CAPITALE, Consultation.REFERENTIEL_DU_NIVEAU_D_URGENCE, sous24h);
        assertThat(niveau.code()).isEqualTo("CONSULTATION_SOUS_24H");
        assertThat(niveau.attributVrai(Consultation.EXIGE_UNE_SUITE)).isTrue();
        assertThat(lue(ABITIBI, Consultation.REFERENTIEL_DU_NIVEAU_D_URGENCE, aucune)
                .attributVrai(Consultation.EXIGE_UNE_SUITE)).isFalse();
        assertThat(colonne("select niveau_urgence_valeur_id from sante_consultation where identifiant = ?",
                "d1000002-0000-4000-8000-000000000002")).isNull();
    }

    @Test
    @DisplayName("chaque établissement inscrit reçoit les 16 valeurs, leurs libellés FR/EN et tous leurs attributs")
    void semenceComplete() {
        List<Map<String, Object>> parEtablissement = base.queryForList("""
                select v.etablissement, count(distinct v.id) as valeurs, count(distinct l.valeur_id || l.langue) as libelles
                from valeur_referentiel v join libelle_referentiel l on l.valeur_id = v.id
                where v.type_cle in ('source-de-la-medication', 'categorie-d-allergie', 'criticite-d-allergie',
                                     'niveau-d-urgence')
                  and v.etablissement in ('SQ-CN', 'SQ-AT')
                group by v.etablissement""");
        assertThat(parEtablissement).hasSize(2).allSatisfy(ligne -> {
            assertThat(((Number) ligne.get("valeurs")).intValue()).isEqualTo(16);
            assertThat(((Number) ligne.get("libelles")).intValue()).isEqualTo(32);
        });

        Integer attributs = base.queryForObject("""
                select count(*) from attribut_referentiel a join valeur_referentiel v on v.id = a.valeur_id
                where v.etablissement = 'SQ-CN' and v.type_cle in ('source-de-la-medication',
                      'categorie-d-allergie', 'criticite-d-allergie', 'niveau-d-urgence')""", Integer.class);
        // 3 sources + 4 catégories + 4 criticités × 2 attributs + 5 niveaux.
        assertThat(attributs).isEqualTo(20);
    }

    @Test
    @DisplayName("les anciennes colonnes de code ont disparu : plus rien ne lit le code d'une valeur")
    void anciennesColonnesRetirees() {
        List<String> restantes = base.queryForList("""
                select table_name || '.' || column_name from information_schema.columns
                where (table_name = 'sante_medication' and column_name = 'source')
                   or (table_name = 'sante_allergie' and column_name in ('categorie', 'criticite'))
                   or (table_name = 'sante_consultation' and column_name = 'niveau_urgence')""", String.class);
        assertThat(restantes).isEmpty();
    }
}
