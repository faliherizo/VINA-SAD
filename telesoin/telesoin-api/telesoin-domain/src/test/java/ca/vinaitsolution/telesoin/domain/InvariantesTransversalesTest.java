package ca.vinaitsolution.telesoin.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.alerte.EtatAlerte;
import ca.vinaitsolution.telesoin.domain.alerte.TransitionAlerte;
import ca.vinaitsolution.telesoin.domain.consentement.Consentement;
import ca.vinaitsolution.telesoin.domain.consentement.PorteeConsentement;
import ca.vinaitsolution.telesoin.domain.consentement.TypesDeBeneficiaireDEssai;
import ca.vinaitsolution.telesoin.domain.education.FicheEducative;
import ca.vinaitsolution.telesoin.domain.education.RemiseFiche;
import ca.vinaitsolution.telesoin.domain.organisation.Equipe;
import ca.vinaitsolution.telesoin.domain.organisation.PointDeService;
import ca.vinaitsolution.telesoin.domain.organisation.Territoire;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.FenetreTemporelle;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.Pagination;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.domain.suivi.EtatSuivi;
import ca.vinaitsolution.telesoin.domain.suivi.OuvertureEpisode;
import ca.vinaitsolution.telesoin.domain.suivi.TransitionSuivi;
import java.time.Instant;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/**
 * Les refus qui traversent le domaine.
 *
 * <p>Un même défaut revient partout : l'objet accepté vide. Un consentement sans bénéficiaire, une
 * équipe sans membre, une transition sans auteur — chacun paraît anodin à la construction, et
 * chacun produit plus tard une ligne dont personne ne sait quoi faire : un accès accordé à
 * personne, des épisodes que nul ne consulte, une histoire qu'on ne peut pas expliquer.
 *
 * <p>Ces refus sont donc vérifiés dans leurs <strong>deux</strong> formes — l'absence et le vide.
 * C'est presque toujours la seconde qui passe en production, parce qu'un formulaire envoie une
 * chaîne vide là où le code attendait {@code null}.
 */
@DisplayName("Invariantes transversales du domaine")
class InvariantesTransversalesTest {

    private static final IdentifiantUsager USAGER = new IdentifiantUsager(UUID.randomUUID());
    private static final IdentifiantEtablissement CIUSSS = new IdentifiantEtablissement("SQ-CN");
    private static final Instant T0 = Instant.parse("2026-08-18T12:00:00Z");

    @Nested
    @DisplayName("Consentement")
    class Consentements {

        private final PorteeConsentement lecture = new PorteeConsentement(true, false, false);

        private Consentement accorder(IdentifiantUsager usager,
                IdentifiantEtablissement etablissement, String beneficiaire, IdentifiantValeur type,
                PorteeConsentement portee, Instant accordeA, String recueilliPar) {
            return Consentement.accorder(usager, etablissement,
                    new Consentement.Beneficiaire(beneficiaire, type, portee), accordeA,
                    recueilliPar);
        }

        @Test
        @DisplayName("il porte son usager, son établissement et son bénéficiaire")
        void exigeSonRattachement() {
            assertThatThrownBy(() -> accorder(null, CIUSSS, "proche.1",
                    TypesDeBeneficiaireDEssai.PROCHE_AIDANT, lecture, T0, "inf.tremblay"))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("usager");
            assertThatThrownBy(() -> accorder(USAGER, null, "proche.1",
                    TypesDeBeneficiaireDEssai.PROCHE_AIDANT, lecture, T0, "inf.tremblay"))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> accorder(USAGER, CIUSSS, null,
                    TypesDeBeneficiaireDEssai.PROCHE_AIDANT, lecture, T0, "inf.tremblay"))
                    .as("un consentement accordé à personne n'ouvre aucun droit vérifiable")
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> accorder(USAGER, CIUSSS, "  ",
                    TypesDeBeneficiaireDEssai.PROCHE_AIDANT, lecture, T0, "inf.tremblay"))
                    .isInstanceOf(RegleMetierViolee.class);
        }

        @Test
        @DisplayName("il porte son type, sa portée, sa date et la personne qui l'a recueilli")
        void exigeSaProvenance() {
            assertThatThrownBy(() -> accorder(USAGER, CIUSSS, "proche.1", null, lecture, T0,
                    "inf.tremblay"))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("bénéficiaire");
            assertThatThrownBy(() -> accorder(USAGER, CIUSSS, "proche.1",
                    TypesDeBeneficiaireDEssai.PROCHE_AIDANT, null, T0, "inf.tremblay"))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> accorder(USAGER, CIUSSS, "proche.1",
                    TypesDeBeneficiaireDEssai.PROCHE_AIDANT, lecture, null, "inf.tremblay"))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("octroi");
            assertThatThrownBy(() -> accorder(USAGER, CIUSSS, "proche.1",
                    TypesDeBeneficiaireDEssai.PROCHE_AIDANT, lecture, T0, null))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> accorder(USAGER, CIUSSS, "proche.1",
                    TypesDeBeneficiaireDEssai.PROCHE_AIDANT, lecture, T0, " "))
                    .isInstanceOf(RegleMetierViolee.class);
        }

        @Test
        @DisplayName("une portée qui n'accorde rien est refusée")
        void porteeVide() {
            // Elle donnerait à un proche un accès qui n'ouvre aucun écran : il conclurait à une
            // panne, et l'usager croirait avoir partagé quelque chose.
            assertThatThrownBy(() -> new PorteeConsentement(false, false, false))
                    .isInstanceOf(RegleMetierViolee.class);
        }

        @Test
        @DisplayName("la consultation des mesures exige à la fois un consentement actif et la portée")
        void consultationExigeLesDeux() {
            Consentement sansLecture = accorder(USAGER, CIUSSS, "proche.1",
                    TypesDeBeneficiaireDEssai.PROCHE_AIDANT, new PorteeConsentement(false, true, false),
                    T0, "inf.tremblay");
            Consentement avecLecture = accorder(USAGER, CIUSSS, "proche.1",
                    TypesDeBeneficiaireDEssai.PROCHE_AIDANT, lecture, T0, "inf.tremblay");

            assertThat(sansLecture.autoriseLaConsultationA(T0)).isFalse();
            assertThat(avecLecture.autoriseLaConsultationA(T0)).isTrue();
            assertThat(avecLecture.autoriseLaConsultationA(T0.minusSeconds(1)))
                    .as("avant l'octroi, il n'ouvre rien")
                    .isFalse();
        }
    }

    @Nested
    @DisplayName("Organisation")
    class Organisation {

        @Test
        @DisplayName("une équipe est rattachée à un point de service et porte un libellé")
        void equipeExigeSonRattachement() {
            IdentifiantEquipe identifiant = new IdentifiantEquipe(UUID.randomUUID());
            Set<String> membres = Set.of("inf.tremblay");

            assertThatThrownBy(() -> Equipe.constituer(identifiant, CIUSSS, null, "Équipe Nord",
                    membres))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("point de service");
            assertThatThrownBy(() -> Equipe.constituer(identifiant, CIUSSS, " ", "Équipe Nord",
                    membres))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> Equipe.constituer(identifiant, CIUSSS, "PS-1", null, membres))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("libellé");
            assertThatThrownBy(() -> Equipe.constituer(identifiant, CIUSSS, "PS-1", "  ", membres))
                    .isInstanceOf(RegleMetierViolee.class);
        }

        @Test
        @DisplayName("retirer le dernier membre est refusé : ses suivis n'auraient plus personne")
        void dernierMembre() {
            /*
             * Le refus n'est pas une politesse : une équipe vide continue de recevoir des épisodes,
             * et ceux-ci restent dans une file que personne n'ouvre. Le message indique donc la
             * manœuvre correcte — réattribuer, puis désactiver.
             */
            Equipe equipe = Equipe.constituer(new IdentifiantEquipe(UUID.randomUUID()), CIUSSS,
                    "PS-1", "Équipe Nord", Set.of("inf.tremblay"));

            assertThatThrownBy(() -> equipe.retirerUnMembre("inf.tremblay"))
                    .isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("Désactivez l'équipe");

            equipe.ajouterUnMembre("inf.gagnon");
            equipe.retirerUnMembre("inf.tremblay");
            assertThat(equipe.membres()).containsExactly("inf.gagnon");
        }

        @Test
        @DisplayName("un membre sans identifiant ne s'ajoute pas")
        void membreSansIdentifiant() {
            Equipe equipe = Equipe.constituer(new IdentifiantEquipe(UUID.randomUUID()), CIUSSS,
                    "PS-1", "Équipe Nord", Set.of("inf.tremblay"));

            assertThatThrownBy(() -> equipe.ajouterUnMembre(null))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> equipe.ajouterUnMembre("  "))
                    .isInstanceOf(RegleMetierViolee.class);
        }

        @Test
        @DisplayName("un point de service et un territoire portent code et libellé")
        void pointDeServiceEtTerritoire() {
            assertThatThrownBy(() -> new PointDeService(null, CIUSSS, "T-1", "Nord", "1 rue"))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new PointDeService(" ", CIUSSS, "T-1", "Nord", "1 rue"))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new PointDeService("PS-1", CIUSSS, "T-1", null, "1 rue"))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new PointDeService("PS-1", CIUSSS, "T-1", " ", "1 rue"))
                    .isInstanceOf(RegleMetierViolee.class);

            assertThatThrownBy(() -> new Territoire("T-1", CIUSSS, null))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new Territoire("T-1", CIUSSS, " "))
                    .isInstanceOf(RegleMetierViolee.class);
        }
    }

    @Nested
    @DisplayName("Contenu éducatif")
    class Education {

        private FicheEducative fiche(String code, String titre, String langue, String publieePar) {
            return new FicheEducative(code, 1, CIUSSS, titre, "Résumé", "Contenu", langue, T0,
                    publieePar);
        }

        @Test
        @DisplayName("une fiche porte un code, un titre et l'auteur de sa publication")
        void exigeSesElements() {
            assertThatThrownBy(() -> fiche(null, "Titre", "fr-CA", "p.tremblay"))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> fiche(" ", "Titre", "fr-CA", "p.tremblay"))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> fiche("F-1", null, "fr-CA", "p.tremblay"))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> fiche("F-1", " ", "fr-CA", "p.tremblay"))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> fiche("F-1", "Titre", "fr-CA", null))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> fiche("F-1", "Titre", "fr-CA", " "))
                    .isInstanceOf(RegleMetierViolee.class);
        }

        @Test
        @DisplayName("sans langue déclarée, la fiche est en français du Québec")
        void langueParDefaut() {
            // La langue commande le choix de la voix de synthèse et la lecture d'écran : la laisser
            // vide ferait lire un texte français avec une prononciation anglaise.
            assertThat(fiche("F-1", "Titre", null, "p.tremblay").langue()).isEqualTo("fr-CA");
            assertThat(fiche("F-1", "Titre", "  ", "p.tremblay").langue()).isEqualTo("fr-CA");
            assertThat(fiche("F-1", "Titre", " en-CA ", "p.tremblay").langue()).isEqualTo("en-CA");
        }

        @Test
        @DisplayName("une remise porte son usager, sa fiche et la personne qui l'a remise")
        void remiseExigeSesElements() {
            assertThatThrownBy(() -> new RemiseFiche(UUID.randomUUID(), null, CIUSSS, "F-1", 1,
                    "inf.tremblay", T0, null))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new RemiseFiche(UUID.randomUUID(), USAGER, null, "F-1", 1,
                    "inf.tremblay", T0, null))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new RemiseFiche(UUID.randomUUID(), USAGER, CIUSSS, null, 1,
                    "inf.tremblay", T0, null))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new RemiseFiche(UUID.randomUUID(), USAGER, CIUSSS, " ", 1,
                    "inf.tremblay", T0, null))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new RemiseFiche(UUID.randomUUID(), USAGER, CIUSSS, "F-1", 1,
                    null, T0, null))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new RemiseFiche(UUID.randomUUID(), USAGER, CIUSSS, "F-1", 1,
                    " ", T0, null))
                    .isInstanceOf(RegleMetierViolee.class);
        }
    }

    @Nested
    @DisplayName("Objets partagés")
    class Partage {

        @Test
        @DisplayName("un contexte d'autorisation porte toujours l'identifiant de son titulaire")
        void contexteExigeSonTitulaire() {
            assertThatThrownBy(() -> new ContexteAutorisation(null, CIUSSS, Set.of(), Set.of()))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new ContexteAutorisation("  ", CIUSSS, Set.of(), Set.of()))
                    .isInstanceOf(RegleMetierViolee.class);
        }

        @Test
        @DisplayName("équipes et rôles absents valent ensembles vides, non une erreur")
        void ensemblesAbsents() {
            /*
             * Un compte fraîchement ouvert n'appartient encore à aucune équipe. Lever ici
             * empêcherait sa première connexion, alors que le refus par défaut suffit : sans rôle,
             * il n'obtient rien.
             */
            ContexteAutorisation contexte =
                    new ContexteAutorisation("adm.gagnon", CIUSSS, null, null);

            assertThat(contexte.equipes()).isEmpty();
            assertThat(contexte.roles()).isEmpty();
            assertThat(contexte.possede(Role.ROLE_TS_INTERVENANT)).isFalse();
        }

        @Test
        @DisplayName("une fenêtre temporelle exige ses deux bornes")
        void fenetreExigeSesBornes() {
            assertThatThrownBy(() -> new FenetreTemporelle(null, T0))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new FenetreTemporelle(T0, null))
                    .isInstanceOf(RegleMetierViolee.class);
        }

        @Test
        @DisplayName("la page suivante avance d'un rang et garde la taille")
        void paginationSuivante() {
            Pagination suivante = new Pagination(2, 50).suivante();

            assertThat(suivante.numeroPage()).isEqualTo(3);
            assertThat(suivante.taillePage()).isEqualTo(50);
        }
    }

    @Nested
    @DisplayName("Transitions")
    class Transitions {

        @Test
        @DisplayName("une transition de suivi porte état, horodatage et auteur")
        void transitionDeSuivi() {
            assertThatThrownBy(() -> new TransitionSuivi(null, T0, "inf.tremblay", null))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new TransitionSuivi(EtatSuivi.ACTIF, null, "inf.tremblay", null))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new TransitionSuivi(EtatSuivi.ACTIF, T0, null, null))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new TransitionSuivi(EtatSuivi.ACTIF, T0, " ", null))
                    .isInstanceOf(RegleMetierViolee.class);
        }

        @Test
        @DisplayName("une transition d'alerte porte état, horodatage et auteur")
        void transitionDAlerte() {
            assertThatThrownBy(() -> new TransitionAlerte(null, T0, "inf.tremblay", null))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new TransitionAlerte(EtatAlerte.GENEREE, null, "inf.tremblay", null))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new TransitionAlerte(EtatAlerte.GENEREE, T0, null, null))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new TransitionAlerte(EtatAlerte.GENEREE, T0, " ", null))
                    .isInstanceOf(RegleMetierViolee.class);
        }

        @Test
        @DisplayName("une note vide ne se présente pas comme une note")
        void noteVide() {
            // Affichée, elle produirait une ligne d'historique sans texte, que le lecteur prendrait
            // pour un commentaire effacé.
            assertThat(new TransitionAlerte(EtatAlerte.GENEREE, T0, "systeme", "   ")
                    .noteEventuelle()).isEmpty();
            assertThat(new TransitionAlerte(EtatAlerte.GENEREE, T0, "systeme", null)
                    .noteEventuelle()).isEmpty();
            assertThat(new TransitionAlerte(EtatAlerte.GENEREE, T0, "systeme", "Escalade")
                    .noteEventuelle()).contains("Escalade");
        }

        @Test
        @DisplayName("une ouverture d'épisode porte son usager, son établissement et son protocole")
        void ouvertureDEpisode() {
            assertThatThrownBy(() -> new OuvertureEpisode(null, CIUSSS, "MPOC-STD", 1,
                    new IdentifiantEquipe(UUID.randomUUID())))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new OuvertureEpisode(USAGER, null, "MPOC-STD", 1,
                    new IdentifiantEquipe(UUID.randomUUID())))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new OuvertureEpisode(USAGER, CIUSSS, null, 1,
                    new IdentifiantEquipe(UUID.randomUUID())))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new OuvertureEpisode(USAGER, CIUSSS, "  ", 1,
                    new IdentifiantEquipe(UUID.randomUUID())))
                    .isInstanceOf(RegleMetierViolee.class);
        }
    }
}
