package ca.vinaitsolution.telesoin.application.sante;

import ca.vinaitsolution.telesoin.application.doubles.PorteesDEssai;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.application.doubles.DepotsEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.ReferentielsDEssai;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.sante.AllergieOuIntolerance;
import ca.vinaitsolution.telesoin.domain.sante.Consultation;
import ca.vinaitsolution.telesoin.domain.sante.LigneDeMedication;
import ca.vinaitsolution.telesoin.domain.sante.SignesVitaux;
import ca.vinaitsolution.telesoin.domain.sante.StatutAllergie;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/**
 * FONC-T03 — sources de la médication, catégories et criticités des allergies, niveaux d'urgence :
 * des référentiels que l'établissement administre. Ce que ces essais établissent, c'est que le
 * comportement suit les <strong>attributs</strong> (ADR-0004) — une valeur ajoutée par
 * l'établissement se comporte selon les attributs qu'il lui donne —, qu'une valeur désactivée ne se
 * choisit plus, et qu'elle reste lisible sur ce qui la référence déjà.
 */
@DisplayName("Listes du dossier de santé en référentiels (FONC-T03)")
class ListesDuDossierEnReferentielsTest {

    private static final IdentifiantUsager USAGER = IdentifiantUsager.de("11111111-1111-4111-8111-111111111111");
    private static final IdentifiantEtablissement CAPITALE = IdentifiantEtablissement.capitaleNationale();
    private static final Instant MAINTENANT = Instant.parse("2027-11-15T12:00:00Z");
    private static final Instant AVANT = MAINTENANT.minus(Duration.ofDays(30));

    private final ReferentielsDEssai referentiels = new ReferentielsDEssai();
    private final DepotsEnMemoire.Allergies allergies = new DepotsEnMemoire.Allergies();
    private final DepotsEnMemoire.Medication medication = new DepotsEnMemoire.Medication();
    private final DepotsEnMemoire.Consentements consentements = new DepotsEnMemoire.Consentements();
    private final DepotsEnMemoire.Consultations consultations = new DepotsEnMemoire.Consultations();
    private final Clock horloge = Clock.fixed(MAINTENANT, ZoneOffset.UTC);

    private static ContexteAutorisation infirmiere() {
        return new ContexteAutorisation("inf.tremblay", CAPITALE, Set.of(), Set.of(Role.ROLE_TS_INTERVENANT));
    }

    private TenirLesAllergies casDesAllergies() {
        return new TenirLesAllergies(allergies, PorteesDEssai.duDossier(consentements, horloge), referentiels.consultation(), horloge);
    }

    private TenirLeProfilMedicamenteux casDeLaMedication() {
        return new TenirLeProfilMedicamenteux(new TenirLeProfilMedicamenteux.Sources(medication, allergies,
                new DepotsEnMemoire.Produits(), PorteesDEssai.duDossier(consentements, horloge), referentiels.consultation()), horloge);
    }

    private TenirLesConsultations casDesConsultations() {
        return new TenirLesConsultations(new TenirLesConsultations.Sources(consultations,
                new DepotsEnMemoire.Problemes(), medication, allergies, PorteesDEssai.duDossier(consentements, horloge), referentiels.consultation()),
                horloge);
    }

    private UUID ajouter(String type, String code, String libelle, Map<String, String> attributs) {
        return referentiels.ajouter(CAPITALE, type, code, libelle, attributs);
    }

    @Nested
    @DisplayName("La source de la médication")
    class Source {

        private TenirLeProfilMedicamenteux.Consignation ligne(String denomination, UUID source, String prescripteur) {
            return new TenirLeProfilMedicamenteux.Consignation(USAGER, null, denomination, "1 comprimé",
                    referentiels.voie(CAPITALE, "ORALE"), source, prescripteur, AVANT, null);
        }

        @Test
        @DisplayName("une source ajoutée dont l'attribut « exige un prescripteur » est faux n'en exige pas, et le refuse")
        void sourceSansPrescripteur() {
            UUID aidant = ajouter(LigneDeMedication.REFERENTIEL_DE_LA_SOURCE, "AIDANT", "Déclaré par l'aidant",
                    Map.of(LigneDeMedication.EXIGE_UN_PRESCRIPTEUR, "false"));

            var profil = casDeLaMedication().consigner(infirmiere(), ligne("Vitamine D", aidant, null));
            assertThat(profil).singleElement().satisfies(vue -> {
                assertThat(vue.source()).isEqualTo(aidant.toString());
                assertThat(vue.sourceLibelle()).isEqualTo("Déclaré par l'aidant");
                assertThat(vue.prescripteur()).isNull();
            });
            assertThatThrownBy(() -> casDeLaMedication().consigner(infirmiere(),
                    ligne("Calcium", aidant, "Dre Gagnon")))
                    .isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("apparence d'une ordonnance");
        }

        @Test
        @DisplayName("une source ajoutée sans attribut fixé prend la valeur par défaut : pas de prescripteur")
        void sourceParDefaut() {
            UUID nouvelle = ajouter(LigneDeMedication.REFERENTIEL_DE_LA_SOURCE, "CARNET", "Carnet de santé", Map.of());

            assertThatCode(() -> casDeLaMedication().consigner(infirmiere(), ligne("Fer", nouvelle, null)))
                    .doesNotThrowAnyException();
        }

        @Test
        @DisplayName("une source désactivée ne se choisit plus, et reste lisible sur les lignes déjà consignées")
        void sourceDesactivee() {
            UUID releve = referentiels.source(CAPITALE, "RELEVE_PHARMACIE");
            casDeLaMedication().consigner(infirmiere(), ligne("Metformine", releve, null));

            referentiels.desactiver(CAPITALE, LigneDeMedication.REFERENTIEL_DE_LA_SOURCE, releve);

            assertThatThrownBy(() -> casDeLaMedication().consigner(infirmiere(), ligne("Ramipril", releve, null)))
                    .isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("désactivée");
            assertThat(casDeLaMedication().consulter(infirmiere(), USAGER)).singleElement()
                    .satisfies(vue -> assertThat(vue.sourceLibelle()).isEqualTo("Relevé de pharmacie"));
        }
    }

    @Nested
    @DisplayName("La catégorie et la criticité d'une allergie")
    class Allergie {

        private TenirLesAllergies.Consignation allergie(String substance, UUID categorie, UUID criticite,
                                                        String reaction) {
            return new TenirLesAllergies.Consignation(USAGER, substance, categorie, criticite, reaction);
        }

        @Test
        @DisplayName("une catégorie ajoutée dont l'attribut « est médicamenteuse » est vrai s'oppose au médicament (M6)")
        void categorieMedicamenteuseAjoutee() {
            UUID biologique = ajouter(AllergieOuIntolerance.REFERENTIEL_DE_LA_CATEGORIE, "BIOLOGIQUE",
                    "Produit biologique", Map.of(AllergieOuIntolerance.EST_MEDICAMENTEUSE, "true"));
            UUID latex = ajouter(AllergieOuIntolerance.REFERENTIEL_DE_LA_CATEGORIE, "LATEX", "Latex", Map.of());
            casDesAllergies().consigner(infirmiere(), allergie("Adalimumab", biologique,
                    referentiels.criticite(CAPITALE, "SEVERE"), "Urticaire"));
            casDesAllergies().consigner(infirmiere(), allergie("Latex", latex,
                    referentiels.criticite(CAPITALE, "SEVERE"), "Eczéma"));

            assertThatThrownBy(() -> casDeLaMedication().consigner(infirmiere(),
                    new TenirLeProfilMedicamenteux.Consignation(USAGER, null, "Adalimumab 40 mg", "1 injection",
                            referentiels.voie(CAPITALE, "ORALE"), referentiels.source(CAPITALE, "PRESCRIPTION"),
                            "Dre Gagnon", AVANT, null)))
                    .isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("allergie à « Adalimumab » (sévère)");
            assertThatCode(() -> casDeLaMedication().consigner(infirmiere(),
                    new TenirLeProfilMedicamenteux.Consignation(USAGER, null, "Gants latex", "au besoin",
                            referentiels.voie(CAPITALE, "ORALE"), referentiels.source(CAPITALE, "PRESCRIPTION"),
                            "Dre Gagnon", AVANT, null)))
                    .as("une catégorie non médicamenteuse ne se rapproche d'aucun produit")
                    .doesNotThrowAnyException();
        }

        @Test
        @DisplayName("une criticité ajoutée se range selon son rang, et exige la réaction selon son attribut")
        void criticiteAjoutee() {
            UUID critique = ajouter(AllergieOuIntolerance.REFERENTIEL_DE_LA_CRITICITE, "CRITIQUE", "Critique",
                    Map.of(AllergieOuIntolerance.RANG_DE_GRAVITE, "9", AllergieOuIntolerance.EXIGE_LA_REACTION, "true"));
            UUID aliment = referentiels.categorie(CAPITALE, "ALIMENT");
            casDesAllergies().consigner(infirmiere(), allergie("Arachide", aliment,
                    referentiels.criticite(CAPITALE, "POTENTIELLEMENT_FATALE"), "Choc"));

            assertThatThrownBy(() -> casDesAllergies().consigner(infirmiere(), allergie("Sésame", aliment, critique, " ")))
                    .isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("réaction observée");
            var volet = casDesAllergies().consigner(infirmiere(), allergie("Sésame", aliment, critique, "Œdème"));

            assertThat(volet.allergies()).extracting(VuesDuDossierDeSante.VueAllergie::substance)
                    .containsExactly("Sésame", "Arachide");
            assertThat(volet.allergies().get(0).gravite()).isEqualTo(9);
            assertThat(volet.allergies().get(0).criticiteLibelle()).isEqualTo("Critique");
        }

        @Test
        @DisplayName("une valeur désactivée ne se choisit plus, et l'allergie qui la porte reste lisible et révisable")
        void valeursDesactivees() {
            UUID moderee = referentiels.criticite(CAPITALE, "MODEREE");
            UUID aliment = referentiels.categorie(CAPITALE, "ALIMENT");
            var volet = casDesAllergies().consigner(infirmiere(), allergie("Arachide", aliment, moderee, "Urticaire"));
            UUID identifiant = UUID.fromString(volet.allergies().get(0).identifiant());

            referentiels.desactiver(CAPITALE, AllergieOuIntolerance.REFERENTIEL_DE_LA_CRITICITE, moderee);
            referentiels.desactiver(CAPITALE, AllergieOuIntolerance.REFERENTIEL_DE_LA_CATEGORIE, aliment);

            assertThatThrownBy(() -> casDesAllergies().consigner(infirmiere(),
                    allergie("Kiwi", referentiels.categorie(CAPITALE, "MEDICAMENT"), moderee, null)))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("désactivée");
            assertThatThrownBy(() -> casDesAllergies().consigner(infirmiere(),
                    allergie("Kiwi", aliment, referentiels.criticite(CAPITALE, "LEGERE"), null)))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("désactivée");
            assertThatThrownBy(() -> casDesAllergies().reviser(infirmiere(), new TenirLesAllergies.Revision(
                    identifiant, StatutAllergie.REQUALIFIEE, moderee, null, "Réévaluée")))
                    .as("requalifier vers une valeur désactivée, c'est la choisir")
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("désactivée");

            var relu = casDesAllergies().reviser(infirmiere(), new TenirLesAllergies.Revision(
                    identifiant, StatutAllergie.INFIRMEE, null, null, "Bilan négatif"));
            assertThat(relu.allergies()).singleElement().satisfies(vue -> {
                assertThat(vue.criticiteLibelle()).isEqualTo("Modérée");
                assertThat(vue.categorieLibelle()).isEqualTo("Aliment");
                assertThat(vue.statut()).isEqualTo("INFIRMEE");
            });
        }
    }

    @Nested
    @DisplayName("Le niveau d'urgence d'une consultation")
    class NiveauDUrgence {

        private UUID ouvrir() {
            return UUID.fromString(casDesConsultations().consigner(infirmiere(), new TenirLesConsultations.Consignation(
                    USAGER, referentiels.valeur(CAPITALE, Consultation.REFERENTIEL_DU_TYPE, "TELECONSULTATION"),
                    "Suivi", MAINTENANT.minus(Duration.ofHours(1)), SignesVitaux.aucun(), null, null, null, null))
                    .identifiant());
        }

        @Test
        @DisplayName("un niveau ajouté dont l'attribut « exige une suite » est faux se conclut sans suite")
        void niveauSansSuite() {
            UUID note = ajouter(Consultation.REFERENTIEL_DU_NIVEAU_D_URGENCE, "NOTE", "Note au dossier",
                    Map.of(Consultation.EXIGE_UNE_SUITE, "false"));

            var close = casDesConsultations().clore(infirmiere(),
                    new TenirLesConsultations.Cloture(ouvrir(), "Constat", note, null));

            assertThat(close.niveauDUrgence()).isEqualTo(note.toString());
            assertThat(close.niveauDUrgenceLibelle()).isEqualTo("Note au dossier");
        }

        @Test
        @DisplayName("un niveau ajouté sans attribut fixé exige une suite : la prudence par défaut")
        void niveauParDefaut() {
            UUID rappel = ajouter(Consultation.REFERENTIEL_DU_NIVEAU_D_URGENCE, "RAPPEL", "Rappel sous 72 h", Map.of());

            assertThatThrownBy(() -> casDesConsultations().clore(infirmiere(),
                    new TenirLesConsultations.Cloture(ouvrir(), "Constat", rappel, null)))
                    .isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("alarme sans rien engager");
        }

        @Test
        @DisplayName("un niveau absent est refusé; un niveau désactivé ne se choisit plus et reste lisible")
        void niveauAbsentOuDesactive() {
            UUID surveillance = referentiels.niveauDUrgence(CAPITALE, "SURVEILLANCE");
            UUID consultation = ouvrir();
            assertThatThrownBy(() -> casDesConsultations().clore(infirmiere(),
                    new TenirLesConsultations.Cloture(consultation, "Constat", null, null)))
                    .isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("niveau d'urgence");
            casDesConsultations().clore(infirmiere(),
                    new TenirLesConsultations.Cloture(consultation, "Constat", surveillance, null));

            referentiels.desactiver(CAPITALE, Consultation.REFERENTIEL_DU_NIVEAU_D_URGENCE, surveillance);

            assertThatThrownBy(() -> casDesConsultations().clore(infirmiere(),
                    new TenirLesConsultations.Cloture(ouvrir(), "Constat", surveillance, null)))
                    .isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("désactivée");
            assertThat(casDesConsultations().consulter(infirmiere(), USAGER))
                    .filteredOn(vue -> vue.identifiant().equals(consultation.toString()))
                    .singleElement()
                    .satisfies(vue -> assertThat(vue.niveauDUrgenceLibelle()).isEqualTo("À surveiller"));
        }
    }
}
