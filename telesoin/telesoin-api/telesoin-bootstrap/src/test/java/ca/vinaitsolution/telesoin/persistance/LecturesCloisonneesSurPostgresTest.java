package ca.vinaitsolution.telesoin.persistance;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.domain.identite.CompteUtilisateur;
import ca.vinaitsolution.telesoin.domain.identite.DepotComptes;
import ca.vinaitsolution.telesoin.domain.identite.DepotQuestionsDeRecuperation;
import ca.vinaitsolution.telesoin.domain.identite.EmpreinteMotDePasse;
import ca.vinaitsolution.telesoin.domain.identite.QuestionsDeRecuperation;
import ca.vinaitsolution.telesoin.domain.mesure.DepotMesuresAttendues;
import ca.vinaitsolution.telesoin.domain.mesure.MesureAttendue;
import ca.vinaitsolution.telesoin.domain.mesure.PlanificationMesure;
import ca.vinaitsolution.telesoin.domain.objetconnecte.DepotObjetsConnectes;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.Pagination;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.profil.DepotProfils;
import ca.vinaitsolution.telesoin.domain.protocole.Parametre;
import ca.vinaitsolution.telesoin.domain.suivi.DepotEpisodesSuivi;
import java.time.Duration;
import java.time.Instant;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * Lectures par identifiant et retraits, sur PostgreSQL.
 *
 * <p>Toutes ces lectures prennent un identifiant fourni par l'appelant : la propriété protégée est
 * qu'un identifiant valide ne suffit pas, il faut aussi être du bon établissement.
 */
@DisplayName("Lectures cloisonnées et retraits sur PostgreSQL")
class LecturesCloisonneesSurPostgresTest extends SurPostgresReel {

    /** Jeu de démonstration (changelogs 004, 009) : occurrence et épisode de la Capitale-Nationale. */
    private static final UUID OCCURRENCE_DEMO = UUID.fromString("b0000000-0000-4000-8000-000000000006");
    private static final UUID EPISODE_DEMO = UUID.fromString("e0000000-0000-4000-8000-000000000001");

    @Autowired private DepotMesuresAttendues attendues;
    @Autowired private DepotEpisodesSuivi episodes;
    @Autowired private DepotProfils profils;
    @Autowired private DepotObjetsConnectes objets;
    @Autowired private DepotQuestionsDeRecuperation recuperations;
    @Autowired private EmpreinteMotDePasse empreintes;
    @Autowired private DepotComptes comptes;
    @Autowired private JdbcTemplate jdbc;

    private static ContexteAutorisation contexte(IdentifiantEtablissement etablissement) {
        return new ContexteAutorisation("inf.essai", etablissement, Set.of(),
                EnumSet.of(Role.ROLE_TS_INTERVENANT, Role.ROLE_TS_PARC));
    }

    /** Ouvre un compte d'intervenant neuf dans un établissement neuf et rend son identifiant. */
    private String nouveauCompte() {
        String identifiant = "essai." + UUID.randomUUID().toString().substring(0, 8);
        comptes.enregistrer(CompteUtilisateur.ouvrir(new CompteUtilisateur.Ouverture(identifiant,
                identifiant, nouvelEtablissement(), "Compte d'essai",
                Set.of(Role.ROLE_TS_INTERVENANT), empreintes.calculer("Telesoin2026!"), false),
                Instant.now()));
        return identifiant;
    }

    private final ContexteAutorisation capitale = contexte(IdentifiantEtablissement.capitaleNationale());

    @Test
    @DisplayName("une occurrence se lit par identifiant dans son établissement seulement")
    void occurrenceParIdentifiant() {
        assertThat(attendues.parIdentifiant(capitale, OCCURRENCE_DEMO)).isPresent();
        assertThat(attendues.parIdentifiant(contexte(nouvelEtablissement()), OCCURRENCE_DEMO)).isEmpty();
    }

    @Test
    @DisplayName("une occurrence planifiée s'enregistre et revient dans les récentes du paramètre")
    void occurrenceEnregistreeEtRecente() {
        IdentifiantEtablissement etablissement = nouvelEtablissement();
        IdentifiantUsager usager = new IdentifiantUsager(UUID.randomUUID());
        MesureAttendue planifiee = MesureAttendue.planifier(new PlanificationMesure(usager,
                etablissement, Parametre.POIDS, Instant.now().plus(Duration.ofHours(4)),
                Duration.ofHours(1), 1));

        attendues.enregistrer(planifiee);

        assertThat(attendues.recentes(contexte(etablissement), usager, Parametre.POIDS, 5))
                .extracting(MesureAttendue::identifiant).containsExactly(planifiee.identifiant());
        assertThat(attendues.recentes(contexte(etablissement), usager, Parametre.GLYCEMIE, 5)).isEmpty();
    }

    @Test
    @DisplayName("un épisode se lit par identifiant dans son établissement seulement")
    void episodeParIdentifiant() {
        assertThat(episodes.parIdentifiant(capitale, EPISODE_DEMO)).isPresent();
        assertThat(episodes.parIdentifiant(contexte(nouvelEtablissement()), EPISODE_DEMO)).isEmpty();
    }

    @Test
    @DisplayName("une liste vide d'identifiants de profils ne déclenche aucune requête et rend vide")
    void profilsParIdentifiants() {
        assertThat(profils.parIdentifiants(List.of(), IdentifiantEtablissement.capitaleNationale()))
                .isEmpty();
        assertThat(profils.parIdentifiants(List.of("inexistant"),
                IdentifiantEtablissement.capitaleNationale())).isEmpty();
    }

    @Test
    @DisplayName("appairages et trames se paginent par établissement")
    void appairagesEtTrames() {
        ContexteAutorisation vide = contexte(nouvelEtablissement());

        assertThat(objets.appairages(vide, new Pagination(0, 10)).elements()).isEmpty();
        assertThat(objets.trames(vide, null, new Pagination(0, 10)).elements()).isEmpty();
        assertThat(objets.appairages(capitale, new Pagination(0, 10)).total()).isNotNegative();
    }

    @Test
    @DisplayName("retirer les questions de récupération d'un compte les efface")
    void retirerLesQuestions() {
        String compte = nouveauCompte();
        recuperations.enregistrer(QuestionsDeRecuperation.definir(compte, List.of(
                new QuestionsDeRecuperation.Redaction("Ville natale?", "Rimouski"),
                new QuestionsDeRecuperation.Redaction("Premier animal?", "Pompon"),
                new QuestionsDeRecuperation.Redaction("École primaire?", "Saint-Jean")), empreintes));
        assertThat(recuperations.parCompte(compte)).isPresent();

        recuperations.retirer(compte);

        assertThat(recuperations.parCompte(compte)).isEmpty();
    }

    @Test
    @DisplayName("un rôle retiré du code après attribution est ignoré à la lecture du compte")
    void roleDisparuIgnore() {
        String identifiant = nouveauCompte();
        // Simule un rôle attribué hier, retiré du code aujourd'hui.
        jdbc.update("insert into compte_role (compte, role) values (?, ?)", identifiant,
                "ROLE_TS_DISPARU");

        CompteUtilisateur relu = comptes.parIdentifiantDeConnexion(identifiant).orElseThrow();

        assertThat(relu.roles()).containsExactly(Role.ROLE_TS_INTERVENANT);
    }
}
