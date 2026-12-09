package ca.vinaitsolution.telesoin.application.cohorte;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.application.doubles.DepotsEnMemoire;
import ca.vinaitsolution.telesoin.application.organisation.PorteeDesEquipes;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.NumeroAssuranceMaladie;
import ca.vinaitsolution.telesoin.domain.partage.Page;
import ca.vinaitsolution.telesoin.domain.partage.Pagination;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.suivi.CritereCohorte;
import ca.vinaitsolution.telesoin.domain.suivi.EpisodeSuivi;
import ca.vinaitsolution.telesoin.domain.suivi.EtatSuivi;
import ca.vinaitsolution.telesoin.domain.suivi.OuvertureEpisode;
import ca.vinaitsolution.telesoin.domain.usager.SourceUsager;
import ca.vinaitsolution.telesoin.domain.usager.Usager;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

/**
 * Cohorte suivie — la liste par laquelle une intervenante décide quel dossier ouvrir.
 *
 * <p>Le cas d'utilisation n'était éprouvé que par HTTP. Or ce qu'il fait de non trivial ne se voit
 * pas dans une réponse : il joint les noms du registre aux épisodes en <strong>une</strong> lecture,
 * et laisse le nom absent plutôt que de l'inventer quand aucune fiche ne porte la personne.
 */
@DisplayName("Cohorte suivie")
class ConsulterCohorteTest {

    private static final IdentifiantEtablissement CIUSSS = new IdentifiantEtablissement("SQ-CN");
    private static final Instant MAINTENANT = Instant.parse("2026-08-24T12:00:00Z");
    private static final Instant OUVERTURE = MAINTENANT.minus(Duration.ofDays(30));

    private DepotsEnMemoire.Episodes episodes;
    private DepotsEnMemoire.Usagers usagers;
    private DepotsEnMemoire.Organisation organisation;
    private ConsulterCohorte consulter;

    private static ContexteAutorisation contexte(Role... roles) {
        return new ContexteAutorisation("qui", CIUSSS, Set.of(), Set.of(roles));
    }

    private EpisodeSuivi ouvrirUnSuivi(IdentifiantUsager usager) {
        EpisodeSuivi episode = EpisodeSuivi.activer(
                new OuvertureEpisode(usager, CIUSSS, "MPOC-STANDARD", 1, null), OUVERTURE, "qui");
        episodes.enregistrer(episode);
        return episode;
    }

    private Usager inscrire(String nom, String prenom) {
        return inscrire(nom, prenom, "TREL48531216");
    }

    private Usager inscrire(String nom, String prenom, String nam) {
        Usager usager = Usager.inscrire(CIUSSS,
                new Usager.Identite(new NumeroAssuranceMaladie(nam), nom, prenom,
                        LocalDate.of(1948, 5, 31), null, null),
                SourceUsager.SAISIE_MANUELLE, OUVERTURE, "qui");
        usagers.enregistrer(usager);
        return usager;
    }

    @BeforeEach
    void preparer() {
        episodes = new DepotsEnMemoire.Episodes();
        usagers = new DepotsEnMemoire.Usagers();
        organisation = new DepotsEnMemoire.Organisation();
        consulter = new ConsulterCohorte(episodes, usagers, new PorteeDesEquipes(organisation),
                Clock.fixed(MAINTENANT, ZoneOffset.UTC));
    }

    @Test
    @DisplayName("chaque ligne porte le nom de la personne, non son identifiant technique")
    void nomsJointsAuxEpisodes() {
        // Une liste de quatre cents « 1111…1111 » ne se parcourt pas : on n'y reconnaît personne.
        Usager usager = inscrire("Tremblay", "Louise");
        ouvrirUnSuivi(usager.identifiant());

        Page<ConsulterCohorte.LigneCohorte> page = consulter.executer(
                contexte(Role.ROLE_TS_INTERVENANT), CritereCohorte.enCours(), Pagination.premiere());

        assertThat(page.elements()).singleElement().satisfies(ligne -> {
            assertThat(ligne.nomAffichage()).isEqualTo(usager.nomAffichage());
            assertThat(ligne.usager()).isEqualTo(usager.identifiant().toString());
            assertThat(ligne.codeProtocole()).isEqualTo("MPOC-STANDARD");
            assertThat(ligne.etat()).isEqualTo(EtatSuivi.ACTIF);
            assertThat(ligne.libelleEtat()).isEqualTo(EtatSuivi.ACTIF.libelle());
            assertThat(ligne.suiviInterrompu()).isFalse();
        });
    }

    @Test
    @DisplayName("on cherche une personne par son nom, sans casse ni accents : le nom est au registre")
    void rechercheParLeNom() {
        Usager louise = inscrire("Tremblay", "Louise");
        Usager gaetan = inscrire("Gagné", "Gaétan", "GAGP48531216");
        ouvrirUnSuivi(louise.identifiant());
        ouvrirUnSuivi(gaetan.identifiant());

        assertThat(chercher("tremb")).containsExactly(louise.nomAffichage());
        assertThat(chercher("gagne")).containsExactly(gaetan.nomAffichage());
        assertThat(chercher("Personne")).isEmpty();
        assertThat(chercher("MPOC")).as("le code de protocole répond toujours")
                .containsExactlyInAnyOrder(louise.nomAffichage(), gaetan.nomAffichage());
        assertThat(chercher(louise.identifiant().toString())).as("un identifiant collé mène droit à l'usager")
                .containsExactly(louise.nomAffichage());
    }

    private java.util.List<String> chercher(String terme) {
        return consulter.executer(contexte(Role.ROLE_TS_INTERVENANT),
                        new CritereCohorte(terme, Set.of(EtatSuivi.ACTIF), null), Pagination.premiere())
                .elements().stream().map(ConsulterCohorte.LigneCohorte::nomAffichage).toList();
    }

    @Test
    @DisplayName("un nom absent reste absent, plutôt que d'être inventé")
    void nomAbsentPlutotQuInvente() {
        /*
         * Un épisode peut précéder le registre. Afficher « Inconnu » laisserait croire à une fiche
         * vide plutôt qu'à une fiche absente — deux situations qui n'appellent pas le même geste.
         */
        ouvrirUnSuivi(new IdentifiantUsager(java.util.UUID.randomUUID()));

        Page<ConsulterCohorte.LigneCohorte> page = consulter.executer(
                contexte(Role.ROLE_TS_INTERVENANT), CritereCohorte.enCours(), Pagination.premiere());

        assertThat(page.elements()).singleElement()
                .extracting(ConsulterCohorte.LigneCohorte::nomAffichage)
                .isNull();
    }

    @Test
    @DisplayName("la durée de suivi est comptée depuis l'activation, en jours")
    void dureeDeSuivi() {
        ouvrirUnSuivi(inscrire("Tremblay", "Louise").identifiant());

        Page<ConsulterCohorte.LigneCohorte> page = consulter.executer(
                contexte(Role.ROLE_TS_PILOTAGE), CritereCohorte.enCours(), Pagination.premiere());

        assertThat(page.elements()).singleElement()
                .extracting(ConsulterCohorte.LigneCohorte::joursDeSuivi)
                .isEqualTo(30L);
    }

    @Test
    @DisplayName("un suivi interrompu est signalé comme tel")
    void suiviInterrompu() {
        Usager usager = inscrire("Tremblay", "Louise");
        EpisodeSuivi episode = ouvrirUnSuivi(usager.identifiant());
        episode.clore(EtatSuivi.HOSPITALISATION, "note", "qui", MAINTENANT);
        episodes.enregistrer(episode);

        Page<ConsulterCohorte.LigneCohorte> page = consulter.executer(
                contexte(Role.ROLE_TS_INTERVENANT),
                new CritereCohorte(null, Set.of(EtatSuivi.HOSPITALISATION), null),
                Pagination.premiere());

        assertThat(page.elements()).singleElement().satisfies(ligne -> {
            assertThat(ligne.suiviInterrompu()).isTrue();
            assertThat(ligne.etat()).isEqualTo(EtatSuivi.HOSPITALISATION);
        });
    }

    @ParameterizedTest
    @EnumSource(value = Role.class, names = {"ROLE_TS_INTERVENANT", "ROLE_TS_PILOTAGE",
            "ROLE_TS_INSCRIPTION"})
    @DisplayName("la cohorte est ouverte aux trois rôles qui la travaillent")
    void habilitationsAcceptees(Role role) {
        assertThat(consulter.executer(contexte(role), CritereCohorte.enCours(),
                Pagination.premiere())).isNotNull();
    }

    @ParameterizedTest
    @EnumSource(value = Role.class, names = {"ROLE_TS_USAGER", "ROLE_TS_PROCHE",
            "ROLE_TS_MILIEU_VIE", "ROLE_TS_PARC", "ROLE_TS_EXTRACTION", "ROLE_TS_ADMINISTRATION"})
    @DisplayName("elle est refusée à qui ne suit pas de dossier")
    void habilitationsRefusees(Role role) {
        // La cohorte nomme des personnes suivies : elle est une donnée clinique, pas une liste.
        assertThatThrownBy(() -> consulter.executer(contexte(role), CritereCohorte.enCours(),
                Pagination.premiere()))
                .isInstanceOf(AccesRefuse.class);
    }
}
