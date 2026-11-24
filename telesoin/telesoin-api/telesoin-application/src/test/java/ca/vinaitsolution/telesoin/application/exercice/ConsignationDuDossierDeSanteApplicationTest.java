package ca.vinaitsolution.telesoin.application.exercice;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.application.doubles.ConsignationDEssai;
import ca.vinaitsolution.telesoin.application.sante.ConsulterLesVoletsPermis.VoletsPermis;
import ca.vinaitsolution.telesoin.application.sante.VoletDuDossierConsignable;
import ca.vinaitsolution.telesoin.domain.exercice.ChampDExerciceNonAutorise;
import ca.vinaitsolution.telesoin.domain.exercice.NatureDeConsignation;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.sante.StatutConsultation;
import java.util.EnumSet;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/**
 * Devis 4.1 (US-452) : les volets du dossier de santé — problèmes, allergies, médication, consultations — se
 * règlent par champ d'exercice, vérifiés au serveur à chaque écriture; sans règle, la permission seule décide.
 */
@DisplayName("Consignation du dossier de santé par champ d'exercice (US-452)")
class ConsignationDuDossierDeSanteApplicationTest {

    private ConsignationDEssai banc;

    @BeforeEach
    void preparer() {
        banc = new ConsignationDEssai().avecLesChampsAttribues();
    }

    private static void refuse(Runnable geste, String volet) {
        assertThatThrownBy(geste::run).isInstanceOf(ChampDExerciceNonAutorise.class)
                .hasMessageContaining("ne vous permet pas de " + volet);
    }

    @Test
    @DisplayName("sans règle, la travailleuse sociale tient chaque volet comme avant")
    void sansRegle() {
        UUID probleme = banc.consignerUnProbleme(banc.travailleuseSociale);
        banc.resoudreLeProbleme(banc.travailleuseSociale, probleme);
        UUID allergie = banc.consignerUneAllergie(banc.travailleuseSociale);
        banc.infirmerLAllergie(banc.travailleuseSociale, allergie);
        UUID ligne = banc.consignerUnMedicament(banc.travailleuseSociale);
        banc.arreterLeMedicament(banc.travailleuseSociale, ligne);
        UUID consultation = banc.ouvrirUneConsultation(banc.travailleuseSociale, null);
        banc.conclureLaConsultation(banc.travailleuseSociale, consultation);

        assertThat(banc.problemes.duDossier(banc.infirmiere, banc.rita.identifiant())).hasSize(1);
        assertThat(banc.voletsPermis.executer(banc.travailleuseSociale))
                .isEqualTo(new VoletsPermis(true, true, true, true));
    }

    @Nested
    @DisplayName("Problèmes de santé réservés aux infirmières")
    class Problemes {

        @Test
        @DisplayName("consigner, résoudre et retirer sont refusés hors du champ, permis dans le champ")
        void chaqueEcriture() {
            UUID resolu = banc.consignerUnProbleme(banc.travailleuseSociale);
            UUID retire = banc.consignerUnProbleme(banc.infirmiere);
            banc.reserverLeVolet(NatureDeConsignation.PROBLEME_DE_SANTE, "INFIRMIERE");
            String volet = "tenir la liste des problèmes de santé";

            refuse(() -> banc.consignerUnProbleme(banc.travailleuseSociale), volet);
            refuse(() -> banc.resoudreLeProbleme(banc.travailleuseSociale, resolu), volet);
            refuse(() -> banc.retirerLeProbleme(banc.travailleuseSociale, retire), volet);

            banc.resoudreLeProbleme(banc.infirmiere, resolu);
            banc.retirerLeProbleme(banc.infirmiere, retire);
            assertThat(banc.problemes.duDossier(banc.infirmiere, banc.rita.identifiant()))
                    .noneMatch(probleme -> probleme.estActif());
        }
    }

    @Nested
    @DisplayName("Volet allergique réservé aux infirmières")
    class Allergies {

        @Test
        @DisplayName("consigner, réviser et déclarer « aucune allergie connue » sont refusés hors du champ")
        void chaqueEcriture() {
            UUID allergie = banc.consignerUneAllergie(banc.infirmiere);
            banc.reserverLeVolet(NatureDeConsignation.ALLERGIE, "INFIRMIERE");
            String volet = "tenir le volet allergique";

            refuse(() -> banc.consignerUneAllergie(banc.travailleuseSociale), volet);
            refuse(() -> banc.infirmerLAllergie(banc.travailleuseSociale, allergie), volet);
            refuse(() -> banc.declarerAucuneAllergie(banc.travailleuseSociale), volet);

            banc.infirmerLAllergie(banc.infirmiere, allergie);
            assertThat(banc.allergies.duDossier(banc.infirmiere, banc.rita.identifiant())).hasSize(1);
        }

        @Test
        @DisplayName("l'agent d'inscription sans champ reconnu ne recueille plus les allergies d'un volet réservé")
        void agentDInscription() {
            ContexteAutorisation inscription = new ContexteAutorisation("inscription.essai", ConsignationDEssai.ICI,
                    Set.of(), EnumSet.of(Role.ROLE_TS_INSCRIPTION));
            assertThat(banc.voletsPermis.executer(inscription))
                    .isEqualTo(new VoletsPermis(false, true, false, false));

            banc.reserverLeVolet(NatureDeConsignation.ALLERGIE, "INFIRMIERE");

            refuse(() -> banc.declarerAucuneAllergie(inscription), "tenir le volet allergique");
            assertThat(banc.voletsPermis.executer(inscription).allergies()).isFalse();
        }
    }

    @Nested
    @DisplayName("Profil médicamenteux réservé aux infirmières")
    class Medication {

        @Test
        @DisplayName("consigner et arrêter sont refusés hors du champ, permis dans le champ")
        void chaqueEcriture() {
            UUID ligne = banc.consignerUnMedicament(banc.infirmiere);
            banc.reserverLeVolet(NatureDeConsignation.MEDICATION, "INFIRMIERE");
            String volet = "tenir le profil médicamenteux";

            refuse(() -> banc.consignerUnMedicament(banc.travailleuseSociale), volet);
            refuse(() -> banc.arreterLeMedicament(banc.travailleuseSociale, ligne), volet);

            banc.arreterLeMedicament(banc.infirmiere, ligne);
            assertThat(banc.medication.duDossier(banc.infirmiere, banc.rita.identifiant()))
                    .noneMatch(existante -> existante.estActive());
        }
    }

    @Nested
    @DisplayName("Consultations réservées aux infirmières")
    class Consultations {

        @Test
        @DisplayName("consigner, conclure et rectifier sont refusés hors du champ, permis dans le champ")
        void chaqueEcriture() {
            UUID ouverte = banc.ouvrirUneConsultation(banc.infirmiere, null);
            UUID close = banc.ouvrirUneConsultation(banc.infirmiere, null);
            banc.conclureLaConsultation(banc.infirmiere, close);
            banc.reserverLeVolet(NatureDeConsignation.CONSULTATION, "INFIRMIERE");
            String volet = "consigner les consultations";

            refuse(() -> banc.ouvrirUneConsultation(banc.travailleuseSociale, null), volet);
            refuse(() -> banc.conclureLaConsultation(banc.travailleuseSociale, ouverte), volet);
            refuse(() -> banc.ouvrirUneConsultation(banc.travailleuseSociale, close), volet);

            banc.conclureLaConsultation(banc.infirmiere, ouverte);
            assertThat(banc.consultations.parIdentifiant(banc.infirmiere, ouverte).orElseThrow().statut())
                    .isEqualTo(StatutConsultation.CLOSE);
        }
    }

    @Test
    @DisplayName("l'écran ne propose que les volets permis : permission et champ d'exercice, ensemble")
    void voletsPermis() {
        banc.reserverLeVolet(NatureDeConsignation.PROBLEME_DE_SANTE, "INFIRMIERE");
        banc.reserverLeVolet(NatureDeConsignation.CONSULTATION, "TRAVAILLEUR_SOCIAL");

        assertThat(banc.voletsPermis.executer(banc.travailleuseSociale))
                .isEqualTo(new VoletsPermis(false, true, true, true));
        assertThat(banc.voletsPermis.executer(banc.infirmiere))
                .isEqualTo(new VoletsPermis(true, true, true, false));
        ContexteAutorisation pilotage = banc.pilotage;
        assertThat(banc.voletsPermis.executer(pilotage)).isEqualTo(new VoletsPermis(false, false, false, false));
    }

    @Nested
    @DisplayName("Catalogue des volets")
    class Catalogue {

        @Test
        @DisplayName("chaque volet offre une seule référence, le volet entier, avec son libellé")
        void references() {
            assertThat(banc.administrer.references(banc.administration))
                    .filteredOn(reference -> reference.nature() == NatureDeConsignation.MEDICATION).singleElement()
                    .satisfies(reference -> {
                        assertThat(reference.reference()).isEqualTo(NatureDeConsignation.REFERENCE_DU_VOLET);
                        assertThat(reference.libelle()).isEqualTo("Profil médicamenteux");
                        assertThat(reference.actif()).isTrue();
                    });
            assertThat(VoletDuDossierConsignable.lesQuatreVolets()).extracting(CatalogueDeConsignation::nature)
                    .containsExactly(NatureDeConsignation.PROBLEME_DE_SANTE, NatureDeConsignation.ALLERGIE,
                            NatureDeConsignation.MEDICATION, NatureDeConsignation.CONSULTATION);
        }

        @Test
        @DisplayName("une autre référence que le volet est refusée en clair; la casse et les blancs ne comptent pas")
        void referenceInconnue() {
            var definie = banc.administrer.definir(banc.administration, new AdministrerLaConsignation.Definition(
                    NatureDeConsignation.ALLERGIE, " VOLET ", Set.of(banc.profession("INFIRMIERE")), true));
            assertThat(definie.reference()).isEqualTo("volet");

            for (String saisie : new String[] {"PENICILLINE", null}) {
                assertThatThrownBy(() -> new VoletDuDossierConsignable(NatureDeConsignation.ALLERGIE)
                        .exigerConnue(ConsignationDEssai.ICI, saisie))
                        .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("le volet entier");
            }
        }

        @Test
        @DisplayName("une nature qui n'est pas un volet du dossier ne s'assemble pas")
        void natureEtrangere() {
            assertThatThrownBy(() -> new VoletDuDossierConsignable(NatureDeConsignation.TYPE_DE_NOTE))
                    .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("TYPE_DE_NOTE");
        }
    }
}
