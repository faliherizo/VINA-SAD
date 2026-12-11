package ca.vinaitsolution.telesoin.application.questionnaire;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.application.mesure.SourcesDesMesures;
import ca.vinaitsolution.telesoin.application.sante.SourcesDuDossierDeSante;
import ca.vinaitsolution.telesoin.application.doubles.DepotsEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.FormulairesEnrichisEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.ReferentielsDEssai;
import ca.vinaitsolution.telesoin.application.doubles.SocleOrganisationnelEnMemoire;
import ca.vinaitsolution.telesoin.domain.mesure.Mesure;
import ca.vinaitsolution.telesoin.domain.organisation.PointDeService;
import ca.vinaitsolution.telesoin.domain.organisation.PortDAttache;
import ca.vinaitsolution.telesoin.domain.organisation.ReferentielsDeLOrganisation;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.ModeCollecte;
import ca.vinaitsolution.telesoin.domain.partage.NumeroAssuranceMaladie;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.profil.ProfilUtilisateur;
import ca.vinaitsolution.telesoin.domain.protocole.Parametre;
import ca.vinaitsolution.telesoin.domain.questionnaire.Destination;
import ca.vinaitsolution.telesoin.domain.questionnaire.OrigineDuPreremplissage;
import ca.vinaitsolution.telesoin.domain.questionnaire.ProprietesDuChamp;
import ca.vinaitsolution.telesoin.domain.questionnaire.Question;
import ca.vinaitsolution.telesoin.domain.questionnaire.ReferentielsDesFormulaires;
import ca.vinaitsolution.telesoin.domain.questionnaire.SituationDeSaisie;
import ca.vinaitsolution.telesoin.domain.questionnaire.TypeQuestion;
import ca.vinaitsolution.telesoin.domain.questionnaire.VersionQuestionnaire;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.domain.sante.ResumeSante;
import ca.vinaitsolution.telesoin.domain.usager.RattachementDeLUsager;
import ca.vinaitsolution.telesoin.domain.usager.SourceUsager;
import ca.vinaitsolution.telesoin.domain.usager.Usager;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/** Sources de préremplissage (critère 4.4) et situation de saisie (critère 4.9), ADR-0032. */
@DisplayName("Sources du dossier et situation de saisie")
class SourcesEtSituationTest {

    private static final IdentifiantEtablissement ICI = IdentifiantEtablissement.capitaleNationale();
    private static final Instant MAINTENANT = Instant.parse("2026-11-19T15:00:00Z");
    private static final ContexteAutorisation INF = new ContexteAutorisation("inf", ICI, Set.of(),
            Set.of(Role.ROLE_TS_INTERVENANT));

    private final DepotsEnMemoire.Usagers usagers = new DepotsEnMemoire.Usagers();
    private final Usager rita = Usager.inscrire(ICI, new Usager.Identite(new NumeroAssuranceMaladie("TREL48531216"),
            "Tremblay", "Rita", LocalDate.of(1948, 5, 31), "418-555-0101", null), SourceUsager.SAISIE_MANUELLE,
            MAINTENANT.minusSeconds(3600), "inscription");

    private static VersionQuestionnaire avecSources(String... sources) {
        List<Question> questions = new java.util.ArrayList<>();
        for (int rang = 0; rang < sources.length; rang++) {
            questions.add(new Question("Q" + rang, "Q" + rang, null, TypeQuestion.TEXTE, List.of(), false, null,
                    ProprietesDuChamp.depuis(null, null, null, sources[rang])));
        }
        questions.add(new Question("LIBRE", "Libre", null, TypeQuestion.TEXTE, List.of(), false));
        return new VersionQuestionnaire("F", 1, "F", questions, List.of(), Instant.EPOCH, Destination.INTERVENANT,
                List.of(), List.of(), null);
    }

    @Nested
    @DisplayName("Sources")
    class Sources {

        @Test
        @DisplayName("la fiche de l'usager donne sa date de naissance, son nom et son téléphone, datés")
        void fiche() {
            usagers.enregistrer(rita);
            SourcesDeLaFicheUsager fiche = new SourcesDeLaFicheUsager(usagers);

            Map<String, OrigineDuPreremplissage> lues = fiche.lire(INF, rita.identifiant(),
                    Set.of(SourcesDeLaFicheUsager.DATE_DE_NAISSANCE, SourcesDeLaFicheUsager.NOM,
                            SourcesDeLaFicheUsager.TELEPHONE), MAINTENANT);

            assertThat(lues.get(SourcesDeLaFicheUsager.DATE_DE_NAISSANCE).valeurLue()).isEqualTo("1948-05-31");
            assertThat(lues.get(SourcesDeLaFicheUsager.NOM).valeurLue()).contains("Tremblay");
            assertThat(lues.get(SourcesDeLaFicheUsager.TELEPHONE).dateDeLaDonnee()).isEqualTo(rita.creeA());
            // US-614 (ADR-0217) : le prénom et le NAM, présenté comme à l'écran.
            Map<String, OrigineDuPreremplissage> identite = fiche.lire(INF, rita.identifiant(),
                    Set.of(SourcesDeLaFicheUsager.PRENOM, SourcesDeLaFicheUsager.NAM), MAINTENANT);
            assertThat(identite.get(SourcesDeLaFicheUsager.PRENOM).valeurLue()).isEqualTo("Rita");
            assertThat(identite.get(SourcesDeLaFicheUsager.NAM).valeurLue()).isEqualTo("TREL-4853-1216");
            assertThat(fiche.declarees()).hasSize(5);
            assertThat(fiche.lire(INF, rita.identifiant(), Set.of("AUTRE"), MAINTENANT)).isEmpty();
            assertThat(fiche.lire(INF, new IdentifiantUsager(java.util.UUID.randomUUID()),
                    Set.of(SourcesDeLaFicheUsager.NOM), MAINTENANT)).isEmpty();
        }

        @Test
        @DisplayName("le dossier de santé se lit par sa seule porte, et une liste vide ne préremplit rien")
        void sante() {
            SourcesDuDossierDeSante sante = new SourcesDuDossierDeSante((contexte, usager) -> new ResumeSante(
                    List.of("Insuffisance cardiaque"), List.of("Pénicilline", "Arachides"), List.of(), null));

            Map<String, OrigineDuPreremplissage> lues = sante.lire(INF, rita.identifiant(),
                    Set.of(SourcesDuDossierDeSante.ALLERGIES, SourcesDuDossierDeSante.MEDICATION,
                            SourcesDuDossierDeSante.PROBLEMES, SourcesDuDossierDeSante.STATUT_ALLERGIQUE), MAINTENANT);

            assertThat(lues).containsOnlyKeys(SourcesDuDossierDeSante.ALLERGIES, SourcesDuDossierDeSante.PROBLEMES);
            assertThat(lues.get(SourcesDuDossierDeSante.ALLERGIES).valeurLue()).isEqualTo("Pénicilline; Arachides");
            assertThat(lues.get(SourcesDuDossierDeSante.ALLERGIES).dateDeLaDonnee()).isEqualTo(MAINTENANT);
            assertThat(sante.lire(INF, rita.identifiant(), Set.of("USAGER.NOM"), MAINTENANT)).isEmpty();
            assertThat(sante.declarees()).hasSize(4);
        }

        @Test
        @DisplayName("la dernière mesure d'un paramètre chiffré, datée de sa prise")
        void mesures() {
            DepotsEnMemoire.Mesures depot = new DepotsEnMemoire.Mesures();
            depot.enregistrer(Mesure.saisie(rita.identifiant(), ICI, Parametre.POIDS, new BigDecimal("72.50"),
                    MAINTENANT.minusSeconds(86400), MAINTENANT, ModeCollecte.SAISIE_INTERVENANT));
            depot.enregistrer(Mesure.saisie(rita.identifiant(), ICI, Parametre.POIDS, new BigDecimal("71.0"),
                    MAINTENANT.minusSeconds(7 * 86400), MAINTENANT, ModeCollecte.SAISIE_INTERVENANT));
            SourcesDesMesures mesures = new SourcesDesMesures(depot);

            Map<String, OrigineDuPreremplissage> lues = mesures.lire(INF, rita.identifiant(),
                    Set.of("MESURE.POIDS", "MESURE.GLYCEMIE"), MAINTENANT);

            assertThat(lues).containsOnlyKeys("MESURE.POIDS");
            assertThat(lues.get("MESURE.POIDS").valeurLue()).isEqualTo("72.5");
            assertThat(lues.get("MESURE.POIDS").dateDeLaDonnee()).isEqualTo(MAINTENANT.minusSeconds(86400));
            assertThat(mesures.declarees()).extracting(SourcesDuDossier.SourceDeclaree::code)
                    .contains("MESURE.POIDS").doesNotContain("MESURE.CHUTE_DETECTEE");
            assertThat(mesures.lire(INF, rita.identifiant(), Set.of("SANTE.ALLERGIES"), MAINTENANT)).isEmpty();
        }

        @Test
        @DisplayName("le catalogue préremplit par question, et refuse une source qu'il ne déclare pas")
        void catalogue() {
            usagers.enregistrer(rita);
            CatalogueDesSourcesDuDossier catalogue = new CatalogueDesSourcesDuDossier(
                    List.of(new SourcesDeLaFicheUsager(usagers)));

            Map<String, OrigineDuPreremplissage> parQuestion = catalogue.preremplir(INF, rita.identifiant(),
                    avecSources(SourcesDeLaFicheUsager.NOM, SourcesDeLaFicheUsager.DATE_DE_NAISSANCE), MAINTENANT);

            assertThat(parQuestion).containsOnlyKeys("Q0", "Q1");
            assertThat(catalogue.preremplir(INF, rita.identifiant(), avecSources(), MAINTENANT)).isEmpty();
            assertThat(CatalogueDesSourcesDuDossier.vide().preremplir(INF, rita.identifiant(),
                    avecSources(SourcesDeLaFicheUsager.NOM), MAINTENANT)).isEmpty();
            assertThatCode(() -> catalogue.exigerConnues(avecSources(SourcesDeLaFicheUsager.NOM).questions()))
                    .doesNotThrowAnyException();
            assertThatThrownBy(() -> catalogue.exigerConnues(avecSources("MESURE.POIDS").questions()))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("MESURE.POIDS");
        }
    }

    @Nested
    @DisplayName("Situation de saisie")
    class Situation {

        private final ReferentielsDEssai referentiels = new ReferentielsDEssai();
        private final FormulairesEnrichisEnMemoire.Profils profils = new FormulairesEnrichisEnMemoire.Profils();
        private final SocleOrganisationnelEnMemoire.Ports ports = new SocleOrganisationnelEnMemoire.Ports();
        private final DepotsEnMemoire.Organisation organisation = new DepotsEnMemoire.Organisation();
        private final SocleOrganisationnelEnMemoire.Rattachements rattachements =
                new SocleOrganisationnelEnMemoire.Rattachements();
        private final SituationDepuisLeDossier situations = new SituationDepuisLeDossier(new SituationDepuisLeDossier.Ports(
                profils, ports, organisation, rattachements, referentiels.consultation()));

        @Test
        @DisplayName("lit la profession, les rôles, les services de l'unité, les programmes et le territoire")
        void complete() {
            profils.enregistrer(ProfilUtilisateur.reconstituer("inf", ICI, "Inf", new IdentifiantValeur(
                    referentiels.profession(ICI, "INFIRMIERE")), null, null, null));
            ports.enregistrer(new PortDAttache(ICI, "inf", "CLSC-1"));
            organisation.enregistrerPointDeService(new PointDeService("CLSC-1", ICI, "T1", "CLSC", null,
                    Optional.empty(), Set.of(new IdentifiantValeur(referentiels.valeur(ICI,
                    ReferentielsDeLOrganisation.SERVICE_OFFERT, "SOINS_INFIRMIERS"))), true));
            rattachements.enregistrer(new RattachementDeLUsager(rita.identifiant(), ICI, Optional.of("T1"),
                    Set.of(new IdentifiantValeur(referentiels.valeur(ICI, ReferentielsDeLOrganisation.PROGRAMME, "SAPA")))));

            SituationDeSaisie situation = situations.situation(INF, rita.identifiant(), " DOMICILE ");

            assertThat(situation).isEqualTo(new SituationDeSaisie(Optional.of("INFIRMIERE"),
                    Set.of("ROLE_TS_INTERVENANT"), Set.of("SOINS_INFIRMIERS"), Set.of("SAPA"), Optional.of("T1"),
                    Optional.of("DOMICILE")));
        }

        @Test
        @DisplayName("ce que le dossier ne dit pas reste inconnu, sans rien inventer")
        void inconnue() {
            ports.enregistrer(new PortDAttache(ICI, "inf", "UNITE-DISPARUE"));

            SituationDeSaisie situation = situations.situation(INF, rita.identifiant(), null);

            assertThat(situation.profession()).isEmpty();
            assertThat(situation.services()).isEmpty();
            assertThat(situation.programmes()).isEmpty();
            assertThat(situation.territoire()).isEmpty();
            assertThat(situation.contexte()).isEmpty();
            assertThat(situations.situation(INF, rita.identifiant(), " ").contexte()).isEmpty();
            assertThat(SituationsDeSaisie.INCONNUE.situation(INF, rita.identifiant(), "DOMICILE"))
                    .isEqualTo(SituationDeSaisie.inconnue());
        }

        @Test
        @DisplayName("refuse un contexte d'intervention inconnu ou désactivé")
        void contexteRefuse() {
            assertThatThrownBy(() -> situations.situation(INF, rita.identifiant(), "SUR_LA_LUNE"))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("SUR_LA_LUNE");
            referentiels.desactiver(ICI, ReferentielsDesFormulaires.CONTEXTE_D_INTERVENTION,
                    referentiels.valeur(ICI, ReferentielsDesFormulaires.CONTEXTE_D_INTERVENTION, "TELECONSULTATION"));
            assertThatThrownBy(() -> situations.situation(INF, rita.identifiant(), "TELECONSULTATION"))
                    .isInstanceOf(RegleMetierViolee.class);
        }
    }
}
