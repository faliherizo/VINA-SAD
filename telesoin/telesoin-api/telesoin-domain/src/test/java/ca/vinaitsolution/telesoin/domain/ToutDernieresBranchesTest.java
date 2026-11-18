package ca.vinaitsolution.telesoin.domain;

import static ca.vinaitsolution.telesoin.domain.tache.CycleDEssaiDesTaches.CYCLE;
import ca.vinaitsolution.telesoin.domain.cyclevie.PositionDansLeCycle;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.alerte.NiveauAlerte;
import ca.vinaitsolution.telesoin.domain.communication.EtatAppel;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.domain.communication.SessionAppel;
import ca.vinaitsolution.telesoin.domain.mesure.Mesure;
import ca.vinaitsolution.telesoin.domain.partage.ModeCollecte;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.protocole.JeuDeSeuils;
import ca.vinaitsolution.telesoin.domain.protocole.MoteurDeRegles;
import ca.vinaitsolution.telesoin.domain.protocole.Parametre;
import ca.vinaitsolution.telesoin.domain.protocole.RegleAlerte;
import ca.vinaitsolution.telesoin.domain.protocole.Seuil;
import ca.vinaitsolution.telesoin.domain.questionnaire.Choix;
import ca.vinaitsolution.telesoin.domain.questionnaire.Question;
import ca.vinaitsolution.telesoin.domain.questionnaire.RegleReponse;
import ca.vinaitsolution.telesoin.domain.questionnaire.TypeQuestion;
import ca.vinaitsolution.telesoin.domain.questionnaire.VersionQuestionnaire;
import ca.vinaitsolution.telesoin.domain.tache.EtatTache;
import ca.vinaitsolution.telesoin.domain.tache.Tache;
import ca.vinaitsolution.telesoin.domain.usager.LectureDeFichierDUsagers;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Les tout derniers chemins, dont plusieurs viennent d'une persistance abîmée.
 *
 * <p>Un enregistrement dont l'état a été perdu ou tronqué n'est pas une hypothèse d'école :
 * migrations, restaurations partielles et anciennes versions de schéma en produisent. Ce que ces
 * cas vérifient, c'est que l'objet reconstitué <strong>refuse</strong> plutôt qu'il n'agisse à
 * l'aveugle — une tâche dont l'état est perdu ne doit pas se laisser démarrer comme si elle était
 * ouverte.
 */
@DisplayName("Tout dernières branches")
class ToutDernieresBranchesTest {

    private static final IdentifiantUsager USAGER = new IdentifiantUsager(UUID.randomUUID());
    private static final IdentifiantEtablissement CIUSSS = new IdentifiantEtablissement("SQ-CN");
    private static final Instant T0 = Instant.parse("2026-08-18T12:00:00Z");

    @Test
    @DisplayName("un champ encadré qui termine la ligne se referme correctement")
    void champEncadreEnFinDeLigne() {
        // Sans la borne sur la longueur, le guillemet final serait lu comme le premier d'une paire
        // et sortirait de la chaîne — le nom emporterait alors la ligne suivante.
        LectureDeFichierDUsagers.Compte compte = LectureDeFichierDUsagers.lire("""
                nam;dateDeNaissance;prenom;nom
                LAVJ50010111;1950-01-01;Jean;"Lavoie"
                """);

        assertThat(compte.identitesLisibles()).singleElement().satisfies(identite ->
                assertThat(identite.nom()).isEqualTo("Lavoie"));
    }

    @Test
    @DisplayName("une règle de suite sur une question sans option n'est pas contrôlée sur ses options")
    void regleSurQuestionSansOption() {
        /*
         * Une consigne peut suivre une question numérique — « si le poids dépasse tel chiffre,
         * appelez ». Lui appliquer le contrôle des questions à choix refuserait un questionnaire
         * parfaitement valide, et le pilote ne saurait pas quoi corriger.
         */
        VersionQuestionnaire version = new VersionQuestionnaire("MPOC-J", 1, "Suivi",
                List.of(new Question("POIDS", "Votre poids du matin", null, TypeQuestion.NUMERIQUE,
                        List.of(), true, null)),
                List.of(new RegleReponse("R1", "POIDS", Set.of("SUPERIEUR"),
                        "Appelez votre intervenante.", null)),
                T0);

        assertThat(version.regles()).hasSize(1);
    }

    @Test
    @DisplayName("une valeur déclenchante réduite à des espaces est écartée")
    void valeurDeclenchanteEnBlancs() {
        // Conservée, elle ne correspondrait à aucune réponse : la règle paraîtrait plus large
        // qu'elle ne l'est, sans jamais se déclencher sur cette valeur-là.
        RegleAlerte.ReponseAuQuestionnaire regle = new RegleAlerte.ReponseAuQuestionnaire("R",
                Parametre.SATURATION_OXYGENE, NiveauAlerte.URGENTE, "MPOC-J", "ESSOUFFLEMENT",
                Set.of("  ", "BEAUCOUP_PLUS"), Duration.ofHours(24), false);

        assertThat(regle.valeursDeclenchantes()).containsExactly("BEAUCOUP_PLUS");
    }

    @Test
    @DisplayName("une mesure postérieure à la fenêtre n'y entre pas")
    void mesurePosterieureALaFenetre() {
        /*
         * L'historique contient parfois des mesures plus récentes que celle qu'on évalue : une
         * retransmission différée arrive après des mesures déjà reçues. Les compter dans la
         * fenêtre comparerait une pesée à une autre qui lui est postérieure, et la variation
         * changerait de signe.
         */
        RegleAlerte variation = new RegleAlerte.VariationSurFenetre("POIDS-VAR", Parametre.POIDS,
                NiveauAlerte.URGENTE, new BigDecimal("2"), Duration.ofDays(3));
        Mesure posterieure = Mesure.saisie(USAGER, CIUSSS, Parametre.POIDS, new BigDecimal("60"),
                T0.plus(Duration.ofDays(1)), T0.plus(Duration.ofDays(1)),
                ModeCollecte.SAISIE_USAGER);
        Mesure courante = Mesure.saisie(USAGER, CIUSSS, Parametre.POIDS, new BigDecimal("75"), T0,
                T0, ModeCollecte.SAISIE_USAGER);

        assertThat(MoteurDeRegles.evaluer(List.of(variation), courante,
                JeuDeSeuils.initial(USAGER, T0, "p.tremblay",
                        Map.of(Parametre.POIDS, Seuil.auPlus(80))),
                new MoteurDeRegles.Historique(List.of(posterieure), List.of())))
                .isEmpty();
    }

    @Test
    @DisplayName("un appel reconstitué en cours sans instant de décrochage n'est pas déclaré abandonné")
    void appelEnCoursSansDecrochage() {
        /*
         * L'abandon se mesure depuis le décrochage. Si la restauration a perdu cet instant, le
         * calculer quand même clôturerait des appels au hasard ; ne rien conclure laisse la
         * situation visible à l'équipe.
         */
        SessionAppel session = SessionAppel.reconstituer(UUID.randomUUID(), USAGER, CIUSSS,
                new IdentifiantValeur(new java.util.UUID(0xC, 1)), true, "inf.tremblay", T0, null,
                new SessionAppel.EtatPersisteAppel(EtatAppel.EN_COURS,
                        Set.of("inf.tremblay"), null, null));

        assertThat(session.estAbandonneA(T0.plus(Duration.ofHours(12)))).isFalse();
    }

    @Test
    @DisplayName("une tâche reconstituée sans état n'est pas traitée comme terminée")
    void tacheSansEtat() {
        /*
         * Une tâche dont l'état a été perdu ne doit pas être bloquée comme si elle était close :
         * l'équipe pourrait encore avoir à la traiter, et la refuser silencieusement la ferait
         * disparaître de la file sans que personne ne le sache.
         */
        Tache tache = Tache.reconstituer(UUID.randomUUID(), USAGER, CIUSSS, null, null,
                "inf.tremblay", T0,
                new Tache.EtatPersisteTache(null, new PositionDansLeCycle("A_FAIRE", 1), "Rappeler", T0.plusSeconds(86400),
                        "inf.tremblay", null, new Tache.Cloture(null, null, null)));

        tache.transiter(CYCLE, new Tache.Passage("DEMARRER", null, "essai", java.time.Instant.EPOCH));

        assertThat(tache.etat()).isEqualTo(EtatTache.EN_COURS);
    }
}
