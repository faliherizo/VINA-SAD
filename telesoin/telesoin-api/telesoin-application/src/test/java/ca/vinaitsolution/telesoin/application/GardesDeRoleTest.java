package ca.vinaitsolution.telesoin.application;

import ca.vinaitsolution.telesoin.application.doubles.PorteesDEssai;
import ca.vinaitsolution.telesoin.application.doubles.ReferentielsDEssai;
import ca.vinaitsolution.telesoin.application.doubles.CyclesDeVieDEssai;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.application.organisation.PorteeDesEquipes;
import ca.vinaitsolution.telesoin.application.tableaubord.ConsulterFileAlertes;
import ca.vinaitsolution.telesoin.application.doubles.DepotsEnMemoire;
import ca.vinaitsolution.telesoin.application.dossier.ConsulterDossierUsager;
import ca.vinaitsolution.telesoin.application.education.GererLeContenuEducatif;
import ca.vinaitsolution.telesoin.application.interpretation.RetenirUneRecommandation;
import ca.vinaitsolution.telesoin.application.questionnaire.RedigerQuestionnaire;
import ca.vinaitsolution.telesoin.application.sante.TenirLaListeDesProblemes;
import ca.vinaitsolution.telesoin.application.sante.TenirLeProfilMedicamenteux;
import ca.vinaitsolution.telesoin.application.sante.TenirLesAllergies;
import ca.vinaitsolution.telesoin.application.sante.TenirLesConsultations;
import ca.vinaitsolution.telesoin.application.tenant.GererLesEtablissements;
import ca.vinaitsolution.telesoin.application.usager.GererLesUsagers;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.Pagination;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Set;
import java.util.function.Consumer;
import java.util.stream.Stream;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

/**
 * Le rôle est vérifié avant tout, sur chaque point d'entrée.
 *
 * <p>Troisième barrière éprouvée séparément, après le cloisonnement
 * ({@link DefenseEnProfondeurTest}) et le titre d'accès au dossier ({@link AucunTitreDAccesTest}).
 * Celle-ci est la plus simple et la plus facile à perdre : une ligne en tête de méthode, qu'un
 * remaniement déplace ou qu'un copier-coller oublie.
 *
 * <p>Les tests existants ne l'atteignaient pas, pour la même raison que les deux autres : ils
 * appellent toujours avec le bon rôle. Un cas d'utilisation dont la garde aurait disparu passait
 * donc toute la suite — et n'aurait été refusé que par le filtre HTTP, c'est-à-dire seulement tant
 * que l'appel vient du web.
 *
 * <p><strong>La commande passée est nulle, délibérément.</strong> Le refus doit précéder toute
 * lecture de ce que l'appelant a envoyé : une garde placée après le premier accès à la commande
 * laisserait une requête malformée provoquer une erreur avant d'être refusée, et ferait fuir par
 * le message d'erreur ce que le refus était censé taire.
 */
@DisplayName("Gardes de rôle des points d'entrée")
class GardesDeRoleTest {

    private static final IdentifiantEtablissement CAPITALE =
            IdentifiantEtablissement.capitaleNationale();
    private static final IdentifiantUsager USAGER =
            IdentifiantUsager.de("11111111-1111-4111-8111-111111111111");
    private static final Clock HORLOGE =
            Clock.fixed(Instant.parse("2026-08-24T12:00:00Z"), ZoneOffset.UTC);

    /** Un magasinier : connu de la plateforme, habilité au parc, et à rien de clinique. */
    private static ContexteAutorisation magasinier() {
        return new ContexteAutorisation("magasin.capitale", CAPITALE, Set.of(),
                Set.of(Role.ROLE_TS_PARC));
    }

    /** Un usager : le rôle le plus large en nombre de porteurs, et le plus restreint en droits. */
    private static ContexteAutorisation usager() {
        return new ContexteAutorisation(USAGER.toString(), CAPITALE, Set.of(),
                Set.of(Role.ROLE_TS_USAGER));
    }

    private static Arguments cas(String intitule, Consumer<ContexteAutorisation> appel) {
        return Arguments.of(intitule, appel);
    }

    static Stream<Arguments> pointsDEntree() {
        DepotsEnMemoire.Consentements consentements = new DepotsEnMemoire.Consentements();
        DepotsEnMemoire.Allergies allergies = new DepotsEnMemoire.Allergies();
        DepotsEnMemoire.Medication medication = new DepotsEnMemoire.Medication();

        PorteeDesEquipes portee = new PorteeDesEquipes(new DepotsEnMemoire.Organisation());
        ConsulterDossierUsager dossier = new ConsulterDossierUsager(new DepotsEnMemoire.Episodes(),
                new ConsulterDossierUsager.Lectures(new DepotsEnMemoire.Mesures(),
                        new DepotsEnMemoire.MesuresAttendues(), new DepotsEnMemoire.Alertes(),
                        new DepotsEnMemoire.Protocoles()), portee, HORLOGE);
        ConsulterFileAlertes file = new ConsulterFileAlertes(new DepotsEnMemoire.Alertes(),
                new DepotsEnMemoire.Episodes(), portee, HORLOGE);
        /*
         * Dépôt nul, volontairement : le registre des établissements n'a pas de double, et il n'en
         * a pas besoin. Si la garde tient, rien ne sera lu — et si elle cède, l'appel échouera sur
         * un dépôt absent plutôt que de réussir en silence. L'erreur serait alors bruyante, ce qui
         * est exactement ce qu'on veut d'une barrière tombée.
         */
        GererLesEtablissements etablissements = new GererLesEtablissements(null, null, null, vise -> HORLOGE);
        GererLesUsagers usagers = new GererLesUsagers(new DepotsEnMemoire.Usagers(), null, HORLOGE,
                new ca.vinaitsolution.telesoin.application.doubles.FicheUsagerEnMemoire.Historique());
        RedigerQuestionnaire questionnaires = new RedigerQuestionnaire(
                new DepotsEnMemoire.RedactionQuestionnaires(),
                new DepotsEnMemoire.Provenances(), null, HORLOGE);
        RetenirUneRecommandation recommandation = new RetenirUneRecommandation(
                new RetenirUneRecommandation.Depots(new DepotsEnMemoire.Syntheses(), new DepotsEnMemoire.Episodes(),
                        new DepotsEnMemoire.Taches()), new CyclesDeVieDEssai().cycles(), PorteesDEssai.duDossier(consentements, HORLOGE), HORLOGE);
        TenirLaListeDesProblemes problemes =
                new TenirLaListeDesProblemes(new DepotsEnMemoire.Problemes(), PorteesDEssai.duDossier(consentements, HORLOGE), HORLOGE);
        TenirLeProfilMedicamenteux profil = new TenirLeProfilMedicamenteux(new TenirLeProfilMedicamenteux.Sources(medication, allergies,
                new DepotsEnMemoire.Produits(), PorteesDEssai.duDossier(consentements, HORLOGE), new ReferentielsDEssai().consultation()), HORLOGE);
        TenirLesAllergies volet = new TenirLesAllergies(allergies, PorteesDEssai.duDossier(consentements, HORLOGE),
                new ReferentielsDEssai().consultation(), HORLOGE);
        TenirLesConsultations consultations = new TenirLesConsultations(new TenirLesConsultations.Sources(
                new DepotsEnMemoire.Consultations(), new DepotsEnMemoire.Problemes(), medication,
                allergies, PorteesDEssai.duDossier(consentements, HORLOGE), new ReferentielsDEssai().consultation()), HORLOGE);
        GererLeContenuEducatif education =
                new GererLeContenuEducatif(new DepotsEnMemoire.Education(),
                        PorteesDEssai.duDossier(consentements, HORLOGE), HORLOGE);

        return Stream.of(
                cas("ConsulterDossierUsager.executer", c -> dossier.executer(c, USAGER)),
                cas("ConsulterFileAlertes.parUsager", c -> file.parUsager(c, USAGER, 10)),
                cas("GererLesEtablissements.reactiver", c -> etablissements.reactiver(c, "SQ-CN")),
                cas("GererLesEtablissements.renommer", c -> etablissements.renommer(c, "SQ-CN", "X")),
                cas("GererLesUsagers.rechercher",
                        c -> usagers.rechercher(c, "tremblay", Pagination.premiere())),
                cas("GererLesUsagers.consulter", c -> usagers.consulter(c, USAGER)),
                cas("GererLesUsagers.comparer", c -> usagers.comparer(c, "TREL48531216")),
                cas("RedigerQuestionnaire.confirmerLeDroitDUsage",
                        c -> questionnaires.confirmerLeDroitDUsage(c, "PHQ-9")),
                cas("RedigerQuestionnaire.retirerLeDroitDUsage",
                        c -> questionnaires.retirerLeDroitDUsage(c, "PHQ-9")),
                cas("RedigerQuestionnaire.provenances", c -> questionnaires.provenances(c)),
                cas("RetenirUneRecommandation.executer", c -> recommandation.executer(c, null)),
                cas("TenirLaListeDesProblemes.resoudre", c -> problemes.resoudre(c, null)),
                cas("TenirLaListeDesProblemes.signalerUneErreur",
                        c -> problemes.signalerUneErreur(c, null)),
                cas("TenirLeProfilMedicamenteux.arreter", c -> profil.arreter(c, null)),
                cas("TenirLeProfilMedicamenteux.chercherUnProduit",
                        c -> profil.chercherUnProduit(c, "salbut")),
                cas("TenirLesAllergies.reviser", c -> volet.reviser(c, null)),
                cas("TenirLesAllergies.declarerAucuneAllergieConnue",
                        c -> volet.declarerAucuneAllergieConnue(c, USAGER)),
                cas("TenirLesConsultations.clore", c -> consultations.clore(c, null)),
                cas("GererLeContenuEducatif.remettre",
                        c -> education.remettre(c, USAGER, "MPOC-SOUFFLE")));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("pointsDEntree")
    @DisplayName("refuse un magasinier, qui n'a aucun titre clinique")
    void refuseLeMagasinier(String intitule, Consumer<ContexteAutorisation> appel) {
        assertThatThrownBy(() -> appel.accept(magasinier()))
                .as("%s doit refuser un rôle non habilité avant toute autre chose", intitule)
                .isInstanceOf(AccesRefuse.class);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("pointsDEntree")
    @DisplayName("refuse un usager, y compris sur les gestes qui le concernent")
    void refuseLUsager(String intitule, Consumer<ContexteAutorisation> appel) {
        /*
         * L'usager est éprouvé à part du magasinier, et ce n'est pas une redondance : il dispose
         * d'un titre sur son propre dossier, ce qui rend certaines gardes plus délicates à écrire.
         * Consulter ses allergies lui est ouvert ; les réviser, non — c'est un acte clinique.
         */
        assertThatThrownBy(() -> appel.accept(usager()))
                .as("%s doit refuser un usager", intitule)
                .isInstanceOf(AccesRefuse.class);
    }
}
