package ca.vinaitsolution.telesoin.application.communication;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.application.doubles.DepotsEnMemoire;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.partage.CalendrierDesEtablissements;
import java.time.Clock;
import java.time.ZoneId;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Le réglage des rappels d'un établissement.
 *
 * <p>Deux asymétries y comptent. La première : le réglage se <strong>lit</strong> plus largement
 * qu'il ne se modifie — une intervenante qui constate qu'un usager ne reçoit rien doit pouvoir
 * vérifier l'horaire avant de signaler une panne, et c'est son premier réflexe.
 *
 * <p>La seconde : l'absence de réglage vaut « le défaut », jamais « pas de rappels ». Un
 * établissement qui n'a rien fixé doit tout de même en recevoir, sans quoi la mise en service
 * commencerait par un silence que personne n'expliquerait.
 */
@DisplayName("Réglage des rappels d'un établissement")
class ReglerLesRappelsTest {

    private static final IdentifiantEtablissement CAPITALE =
            IdentifiantEtablissement.capitaleNationale();
    private static final IdentifiantEtablissement ABITIBI =
            IdentifiantEtablissement.abitibiTemiscamingue();

    private DepotsEnMemoire.Reglages reglages;
    private ReglerLesRappels regler;

    /** La Capitale à l'heure de l'Est, l'Abitibi réglée sur Vancouver : deux calendriers distincts. */
    private final CalendrierDesEtablissements calendrier = etablissement -> Clock.system(
            etablissement.equals(ABITIBI) ? ZoneId.of("America/Vancouver") : ZoneId.of("America/Toronto"));

    @BeforeEach
    void preparer() {
        reglages = new DepotsEnMemoire.Reglages(calendrier);
        regler = new ReglerLesRappels(reglages, new HoraireDesRappels(reglages, calendrier));
    }

    private ContexteAutorisation contexte(IdentifiantEtablissement etablissement, Role... roles) {
        return new ContexteAutorisation("pilote.clinique", etablissement, Set.of(),
                roles.length == 0 ? EnumSet.noneOf(Role.class) : EnumSet.copyOf(List.of(roles)));
    }

    private ContexteAutorisation pilote() {
        return contexte(CAPITALE, Role.ROLE_TS_PILOTAGE);
    }

    private static ReglerLesRappels.Commande commande(String debut, String fin, int avance,
                                                      int grace, String fuseau) {
        return new ReglerLesRappels.Commande(debut, fin, avance, grace, fuseau);
    }

    @Test
    @DisplayName("sans réglage fixé, le défaut est rendu, et il se dit tel")
    void defautAnnonceCommeTel() {
        /*
         * L'écran doit pouvoir distinguer « personne n'a rien décidé » de « quelqu'un a décidé
         * exactement cela » : le premier appelle une décision, le second non.
         */
        ReglerLesRappels.VueReglage vue = regler.consulter(pilote());

        assertThat(vue.parDefaut()).isTrue();
        assertThat(vue.debutDeLaJournee()).isEqualTo("08:00");
        assertThat(vue.finDeLaJournee()).isEqualTo("20:00");
        assertThat(vue.avanceEnMinutes()).isEqualTo(240);
        assertThat(vue.graceEnMinutes()).isEqualTo(360);
        assertThat(vue.fuseau()).isEqualTo("America/Toronto");
        assertThat(vue.fuseauImpose()).isFalse();
    }

    @Test
    @DisplayName("le défaut suit le fuseau de l'établissement, et non l'heure de l'Est pour tous")
    void defautAuFuseauDeLEtablissement() {
        // Avant DYN-05, le défaut fixait America/Toronto quel que soit l'établissement.
        ReglerLesRappels.VueReglage vue = regler.consulter(contexte(ABITIBI, Role.ROLE_TS_PILOTAGE));

        assertThat(vue.fuseau()).isEqualTo("America/Vancouver");
        assertThat(vue.fuseauImpose()).isFalse();
    }

    @Test
    @DisplayName("sans fuseau saisi, l'horaire suit celui de l'établissement; un fuseau nommé s'impose")
    void fuseauFacultatif() {
        ContexteAutorisation abitibi = contexte(ABITIBI, Role.ROLE_TS_PILOTAGE);

        ReglerLesRappels.VueReglage suivi = regler.enregistrer(abitibi,
                commande("07:30", "21:00", 120, 180, " "));
        assertThat(suivi.fuseau()).isEqualTo("America/Vancouver");
        assertThat(suivi.fuseauImpose()).isFalse();
        assertThat(regler.consulter(abitibi).fuseauImpose()).isFalse();

        ReglerLesRappels.VueReglage impose = regler.enregistrer(abitibi,
                commande("07:30", "21:00", 120, 180, "America/Toronto"));
        assertThat(impose.fuseau()).isEqualTo("America/Toronto");
        assertThat(regler.consulter(abitibi).fuseauImpose()).isTrue();

        assertThat(regler.enregistrer(abitibi, commande("07:30", "21:00", 120, 180, null))
                .fuseauImpose()).isFalse();
    }

    @Test
    @DisplayName("un réglage enregistré est rendu tel quel, et cesse d'être le défaut")
    void enregistrerPuisRelire() {
        /*
         * L'écran affiche ce que « enregistrer » rend, sans relire. Rendre autre chose que le
         * réglage écrit ferait douter le pilote d'un geste qui a pourtant abouti, et le lui ferait
         * refaire — jusqu'à ce qu'il conclue que la fonction ne marche pas.
         */
        ReglerLesRappels.VueReglage rendue = regler.enregistrer(pilote(),
                commande("07:30", "21:00", 120, 180, "America/Toronto"));

        assertThat(rendue.parDefaut()).isFalse();
        assertThat(rendue.debutDeLaJournee()).isEqualTo("07:30");
        assertThat(rendue.avanceEnMinutes()).isEqualTo(120);

        ReglerLesRappels.VueReglage vue = regler.consulter(pilote());
        assertThat(vue.parDefaut()).isFalse();
        assertThat(vue.debutDeLaJournee()).isEqualTo("07:30");
        assertThat(vue.finDeLaJournee()).isEqualTo("21:00");
        assertThat(vue.avanceEnMinutes()).isEqualTo(120);
        assertThat(vue.graceEnMinutes()).isEqualTo(180);
    }

    @Test
    @DisplayName("le réglage appartient à l'établissement du contexte, jamais à un autre")
    void cloisonneParEtablissement() {
        regler.enregistrer(pilote(), commande("07:30", "21:00", 120, 180, "America/Toronto"));

        assertThat(regler.consulter(contexte(ABITIBI, Role.ROLE_TS_PILOTAGE)).parDefaut())
                .as("l'horaire de la Capitale n'existe pas pour l'Abitibi")
                .isTrue();
    }

    @Test
    @DisplayName("un horaire mal formé est refusé en nommant le champ fautif")
    void horaireMalForme() {
        // Le formulaire doit pouvoir placer le message sur le bon champ ; « format invalide » sans
        // dire lequel oblige à tout relire.
        assertThatThrownBy(() -> regler.enregistrer(pilote(),
                commande("8h", "20:00", 240, 360, "America/Toronto")))
                .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("ouverture");
        assertThatThrownBy(() -> regler.enregistrer(pilote(),
                commande("08:00", null, 240, 360, "America/Toronto")))
                .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("fermeture");
    }

    @Test
    @DisplayName("un fuseau inconnu est refusé en proposant un exemple")
    void fuseauInconnu() {
        /*
         * Sans fuseau juste, « ne rien envoyer avant huit heures » se lirait en temps universel et
         * réveillerait les usagers à trois heures du matin — le défaut même que ce réglage existe
         * pour empêcher.
         */
        assertThatThrownBy(() -> regler.enregistrer(pilote(),
                commande("08:00", "20:00", 240, 360, "Quelque/Part")))
                .isInstanceOf(RegleMetierViolee.class)
                .hasMessageContaining("America/Toronto");
    }

    @Test
    @DisplayName("les invariantes du domaine s'appliquent au réglage saisi")
    void invariantesDuDomaine() {
        assertThatThrownBy(() -> regler.enregistrer(pilote(),
                commande("20:00", "08:00", 240, 360, "America/Toronto")))
                .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("aucune plage");
        assertThatThrownBy(() -> regler.enregistrer(pilote(),
                commande("08:00", "20:00", 0, 360, "America/Toronto")))
                .isInstanceOf(RegleMetierViolee.class);
        assertThatThrownBy(() -> regler.enregistrer(pilote(),
                commande("08:00", "20:00", 240, 2000, "America/Toronto")))
                .isInstanceOf(RegleMetierViolee.class);
    }

    @Test
    @DisplayName("seul le pilotage modifie ; l'équipe lit pour pouvoir expliquer un silence")
    void habilitations() {
        for (Role role : List.of(Role.ROLE_TS_INTERVENANT, Role.ROLE_TS_INSCRIPTION,
                Role.ROLE_TS_PILOTAGE)) {
            assertThat(regler.consulter(contexte(CAPITALE, role)))
                    .as("lecture pour %s", role).isNotNull();
        }

        assertThatThrownBy(() -> regler.enregistrer(
                contexte(CAPITALE, Role.ROLE_TS_INTERVENANT),
                commande("06:00", "23:00", 240, 360, "America/Toronto")))
                .as("une intervenante ne décide pas seule que les rappels partiront à six heures")
                .isInstanceOf(AccesRefuse.class);
        assertThatThrownBy(() -> regler.consulter(contexte(CAPITALE)))
                .isInstanceOf(AccesRefuse.class);
    }
}
