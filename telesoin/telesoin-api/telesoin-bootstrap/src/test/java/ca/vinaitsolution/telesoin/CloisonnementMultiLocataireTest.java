package ca.vinaitsolution.telesoin;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.application.cohorte.ConsulterCohorte;
import ca.vinaitsolution.telesoin.application.communication.EchangerDesMessages;
import ca.vinaitsolution.telesoin.application.communication.PasserUnAppel;
import ca.vinaitsolution.telesoin.application.dossier.ConsulterDossierUsager;
import ca.vinaitsolution.telesoin.application.education.GererLeContenuEducatif;
import ca.vinaitsolution.telesoin.application.objetconnecte.ConnecterUnAppareil;
import ca.vinaitsolution.telesoin.application.parc.GererLeParc;
import ca.vinaitsolution.telesoin.application.tableaubord.ConsulterFileAlertes;
import ca.vinaitsolution.telesoin.application.usager.GererLesUsagers;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.Pagination;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.suivi.CritereCohorte;
import ca.vinaitsolution.telesoin.essais.EssaiDIntegration;
import java.util.EnumSet;
import java.util.Set;
import java.util.function.Consumer;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import ca.vinaitsolution.telesoin.domain.partage.Role;

/**
 * Cloisonnement multi-locataire : ce qu'un établissement ne voit jamais de l'autre.
 *
 * <p>Le cloisonnement était déjà rigoureux <em>en base</em> : chaque table porte son établissement,
 * chaque requête le filtre, et un essai le vérifiait sur PostgreSQL pour les alertes. Il l'était
 * beaucoup moins <em>à l'entrée</em> : l'établissement voyageait dans un en-tête HTTP, et il
 * suffisait de le changer pour se déclarer d'ailleurs. C'est l'authentification qui a fermé cette
 * porte — le compte porte son établissement, personne ne le choisit.
 *
 * <p>Restait à établir que la règle tient sur <strong>toute la surface</strong>, et pas seulement
 * là où un essai l'avait vérifiée. Ce balayage prend les données de démonstration de la
 * Capitale-Nationale et les demande, une par une, au nom de l'Abitibi-Témiscamingue.
 *
 * <p>Deux réponses sont acceptables, et une seule ne l'est pas : « refusé » et « introuvable » sont
 * justes — la seconde est même préférable, elle ne confirme pas l'existence de la ressource. Rendre
 * la donnée ne l'est jamais.
 */
@EssaiDIntegration
@SpringBootTest(properties = "spring.datasource.url="
        + "jdbc:h2:mem:telesoin-cloisonnement;DB_CLOSE_DELAY=-1;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;"
        + "DEFAULT_NULL_ORDERING=HIGH")
@ActiveProfiles("dev")
@DisplayName("Cloisonnement multi-locataire")
class CloisonnementMultiLocataireTest {

    /** Usager du jeu de démonstration, suivi en Capitale-Nationale. */
    private static final IdentifiantUsager USAGER_CAPITALE =
            IdentifiantUsager.de("11111111-1111-4111-8111-111111111111");

    @Autowired private ConsulterDossierUsager consulterDossierUsager;
    @Autowired private ConsulterFileAlertes consulterFileAlertes;
    @Autowired private ConsulterCohorte consulterCohorte;
    @Autowired private GererLesUsagers gererLesUsagers;
    @Autowired private EchangerDesMessages echangerDesMessages;
    @Autowired private GererLeContenuEducatif gererLeContenuEducatif;
    @Autowired private PasserUnAppel passerUnAppel;
    @Autowired private GererLeParc gererLeParc;
    @Autowired private ConnecterUnAppareil connecterUnAppareil;

    /**
     * Intervenante de l'Abitibi-Témiscamingue, tous rôles professionnels réunis.
     *
     * <p>Volontairement suréquipée : si le cloisonnement tenait par manque de rôle plutôt que par
     * l'établissement, ce balayage ne prouverait rien. Ici, le seul obstacle possible est le
     * cloisonnement lui-même.
     */
    private ContexteAutorisation abitibi() {
        return new ContexteAutorisation("inf.abitibi",
                IdentifiantEtablissement.abitibiTemiscamingue(), Set.of(),
                EnumSet.of(Role.ROLE_TS_INTERVENANT, Role.ROLE_TS_PILOTAGE,
                        Role.ROLE_TS_INSCRIPTION, Role.ROLE_TS_PARC, Role.ROLE_TS_EXTRACTION));
    }

    private ContexteAutorisation capitale() {
        return new ContexteAutorisation("inf.tremblay",
                IdentifiantEtablissement.capitaleNationale(), Set.of(),
                EnumSet.of(Role.ROLE_TS_INTERVENANT, Role.ROLE_TS_PILOTAGE,
                        Role.ROLE_TS_INSCRIPTION, Role.ROLE_TS_PARC, Role.ROLE_TS_EXTRACTION));
    }

    /** Une lecture qui refuse ou ne trouve rien est juste ; une lecture qui rend la donnée, non. */
    private void neDoitRienRendre(String quoi, Consumer<ContexteAutorisation> lecture) {
        try {
            lecture.accept(abitibi());
        } catch (AccesRefuse | RessourceIntrouvable refusJuste) {
            return;
        }
        throw new AssertionError(
                "« %s » a été rendu à un établissement qui n'en est pas propriétaire.".formatted(quoi));
    }

    @Test
    @DisplayName("le dossier d'un usager d'un autre établissement n'est ni lisible ni devinable")
    void leDossierEstCloisonne() {
        // Il l'est bien pour son propriétaire : sans cette vérification, le balayage passerait
        // aussi sur une base vide, et ne prouverait rien.
        assertThat(consulterDossierUsager.executer(capitale(), USAGER_CAPITALE)).isNotNull();

        neDoitRienRendre("dossier de télésuivi",
                contexte -> consulterDossierUsager.executer(contexte, USAGER_CAPITALE));
    }

    @Test
    @DisplayName("les listes ne laissent pas filtrer les données de l'autre établissement")
    void lesListesSontCloisonnees() {
        assertThat(consulterFileAlertes.parUsager(abitibi(), USAGER_CAPITALE, 10)).isEmpty();

        assertThat(consulterCohorte.executer(abitibi(), CritereCohorte.enCours(),
                Pagination.premiere()).elements())
                .as("la cohorte d'un établissement ne contient que ses propres suivis")
                .allSatisfy(ligne -> assertThat(ligne.usager())
                        .isNotEqualTo(USAGER_CAPITALE.toString()));

        assertThat(gererLesUsagers.rechercher(abitibi(), "Tremblay", Pagination.premiere())
                .elements())
                .as("le registre des usagers est cloisonné comme le reste")
                .isEmpty();

        assertThat(gererLeParc.inventaire(abitibi(), null, null, Pagination.premiere()).elements())
                .as("l'inventaire du parc ne montre pas les appareils de l'autre établissement")
                .allSatisfy(ligne -> assertThat(ligne.numeroDeSerie()).doesNotStartWith("SIM-"));
    }

    /**
     * Les lectures de listes.
     *
     * <p>Elles ne refusent pas : elles rendent une liste vide, parce que la requête est filtrée sur
     * l'établissement de l'appelant et qu'aucune ligne n'y répond. C'est acceptable — et même
     * préférable à un refus, qui confirmerait l'existence du dossier interrogé.
     *
     * <p>Ce qui doit être vérifié, c'est donc que la liste est bien <strong>vide</strong>, et non
     * qu'une exception a été levée. Les vérifier avec la même exigence que les lectures unitaires
     * ferait échouer l'essai sur le comportement correct.
     */
    @Test
    @DisplayName("les lectures d'usager ne rendent rien au-delà de la frontière")
    void aucuneLectureNeTraverse() {
        assertThat(echangerDesMessages.fil(abitibi(), USAGER_CAPITALE, Pagination.premiere())
                .elements()).as("fil de messages").isEmpty();
        assertThat(gererLeContenuEducatif.mesFiches(abitibi(), USAGER_CAPITALE))
                .as("fiches éducatives remises").isEmpty();
        assertThat(passerUnAppel.appelsOuvertsDe(abitibi(), USAGER_CAPITALE))
                .as("appels ouverts").isEmpty();
        assertThat(passerUnAppel.historique(abitibi(), USAGER_CAPITALE, Pagination.premiere())
                .elements()).as("historique des appels").isEmpty();
        assertThat(connecterUnAppareil.appairagesDe(abitibi(), USAGER_CAPITALE))
                .as("appairages d'objets connectés").isEmpty();

        // Contre-épreuve : vu de son propre établissement, le même dossier n'est pas vide. Sans
        // elle, ce balayage passerait tout aussi bien sur une base sans données — et ne prouverait
        // rien du cloisonnement.
        assertThat(gererLeContenuEducatif.mesFiches(capitale(), USAGER_CAPITALE))
                .as("les fiches existent bel et bien chez leur propriétaire").isNotEmpty();
    }

    @Test
    @DisplayName("aucune écriture ne traverse la frontière")
    void aucuneEcritureNeTraverse() {
        assertThatThrownBy(() -> echangerDesMessages.envoyer(abitibi(), USAGER_CAPITALE,
                "Message venu d'ailleurs."))
                .as("écrire au dossier d'un autre établissement")
                .isInstanceOfAny(AccesRefuse.class, RessourceIntrouvable.class);

        assertThatThrownBy(() -> gererLeContenuEducatif.remettre(abitibi(), USAGER_CAPITALE,
                "OXYMETRE-BON-USAGE"))
                .as("remettre une fiche au dossier d'un autre établissement")
                .isInstanceOfAny(AccesRefuse.class, RessourceIntrouvable.class);
    }
}
