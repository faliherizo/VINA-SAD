package ca.vinaitsolution.telesoin.domain.demande;

import static ca.vinaitsolution.telesoin.domain.demande.DemandeDeServiceTest.EQUIPE;
import static ca.vinaitsolution.telesoin.domain.demande.DemandeDeServiceTest.MAINTENANT;
import static ca.vinaitsolution.telesoin.domain.demande.DemandeDeServiceTest.RECUE;
import static ca.vinaitsolution.telesoin.domain.demande.DemandeDeServiceTest.REGULIERE;
import static ca.vinaitsolution.telesoin.domain.demande.DemandeDeServiceTest.URGENTE;
import static ca.vinaitsolution.telesoin.domain.demande.DemandeDeServiceTest.AUTRE_EQUIPE;
import static ca.vinaitsolution.telesoin.domain.demande.DemandeDeServiceTest.acte;
import static ca.vinaitsolution.telesoin.domain.demande.DemandeDeServiceTest.recue;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.demande.EvenementDeDemande.Changement;
import ca.vinaitsolution.telesoin.domain.demande.EvenementDeDemande.Imputation;
import ca.vinaitsolution.telesoin.domain.demande.EvenementDeDemande.Nature;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.rapport.StatistiquesDeDelais;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

@DisplayName("Historique, jalons, orientations et listes d'attente des demandes (critères 2.2 à 2.5)")
class HistoriqueEtOrientationTest {

    private static final Imputation IMPUTATION = new Imputation("inf.roy", RECUE, MAINTENANT);

    @Nested
    @DisplayName("Ligne d'historique")
    class Ligne {

        @Test
        @DisplayName("refuse une ligne sans état, sans version, ou dont la transition ne correspond pas à sa nature")
        void forme() {
            assertThatThrownBy(() -> new EvenementDeDemande(UUID.randomUUID(), Nature.ASSIGNATION, null,
                    NatureDeDemande.NOUVELLE, null, 1, null, null, IMPUTATION)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new EvenementDeDemande(UUID.randomUUID(), Nature.ASSIGNATION, " ",
                    NatureDeDemande.NOUVELLE, null, 1, null, null, IMPUTATION)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new EvenementDeDemande(UUID.randomUUID(), Nature.ASSIGNATION, "RECUE",
                    NatureDeDemande.NOUVELLE, null, 0, null, null, IMPUTATION)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new EvenementDeDemande(UUID.randomUUID(), Nature.TRANSITION, "RECUE",
                    NatureDeDemande.NOUVELLE, null, 1, null, null, IMPUTATION)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new EvenementDeDemande(UUID.randomUUID(), Nature.ASSIGNATION, "RECUE",
                    NatureDeDemande.NOUVELLE, "PRENDRE", 1, null, null, IMPUTATION)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new EvenementDeDemande(UUID.randomUUID(), Nature.ASSIGNATION, "RECUE",
                    NatureDeDemande.NOUVELLE, null, 1, null, "x".repeat(513), IMPUTATION))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("512");
        }

        @Test
        @DisplayName("normalise motif et changement, et exige un auteur")
        void normalise() {
            EvenementDeDemande ligne = new EvenementDeDemande(UUID.randomUUID(), Nature.ASSIGNATION, "RECUE",
                    NatureDeDemande.NOUVELLE, null, 1, null, "  ", IMPUTATION);
            assertThat(ligne.motif()).isNull();
            assertThat(ligne.changement()).isEqualTo(Changement.AUCUN);
            assertThat(ligne.estUneAssignation()).isFalse();
            assertThat(new Changement("  ", " x ")).isEqualTo(new Changement(null, "x"));
            assertThat(new Changement(" a ", " ")).isEqualTo(new Changement("a", null));
            assertThatThrownBy(() -> new Imputation(null, RECUE, MAINTENANT)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new Imputation(" ", RECUE, MAINTENANT)).isInstanceOf(RegleMetierViolee.class);
        }

        @Test
        @DisplayName("une prise en charge est une transition vers un état « en cours », rien d'autre")
        void priseEnCharge() {
            assertThat(new EvenementDeDemande(UUID.randomUUID(), Nature.TRANSITION, "S", NatureDeDemande.EN_ATTENTE,
                    "SUSPENDRE", 1, null, "m", IMPUTATION).estUnePriseEnCharge()).isFalse();
            assertThat(new EvenementDeDemande(UUID.randomUUID(), Nature.ORIENTATION, "C", NatureDeDemande.EN_COURS,
                    null, 1, null, null, IMPUTATION).estUnePriseEnCharge()).isFalse();
        }
    }

    @Test
    @DisplayName("la file se lit par défaut sur toutes les demandes ouvertes, tous services confondus")
    void critereDeLaFile() {
        DepotDemandes.Lecture lecture = new DepotDemandes.Lecture(MAINTENANT, java.util.Set.of(URGENTE));
        DepotDemandes.Critere parDefaut = new DepotDemandes.Critere(null, null, null, lecture);

        assertThat(parDefaut.categorie()).isEqualTo(CategorieDeFile.OUVERTES);
        assertThat(parDefaut.service()).isEmpty();
        assertThat(parDefaut.territoire()).isEmpty();
        assertThat(lecture.prioritesUrgentes()).containsExactly(URGENTE);
        assertThat(new DepotDemandes.Critere(CategorieDeFile.ECHUES, Optional.of(REGULIERE), Optional.empty(), lecture)
                .service()).contains(REGULIERE);
    }

    @Test
    @DisplayName("US-574 : le territoire de la file est le code de la demande, en majuscules, sans blancs; vide, aucun")
    void territoireDeLaFile() {
        DepotDemandes.Lecture lecture = new DepotDemandes.Lecture(MAINTENANT, java.util.Set.of());

        assertThat(new DepotDemandes.Critere(null, null, Optional.of("  qc-03 "), lecture).territoire())
                .contains("QC-03");
        assertThat(new DepotDemandes.Critere(null, null, Optional.of("   "), lecture).territoire()).isEmpty();
        assertThat(new DepotDemandes.Critere(null, null, Optional.empty(), lecture).territoire()).isEmpty();
    }

    @Nested
    @DisplayName("Jalons et délais (critère 2.3)")
    class Jalons {

        @Test
        @DisplayName("retient le premier de chaque jalon, et rien pour un jalon non atteint")
        void premiers() {
            DemandeDeService demande = recue();
            assertThat(JalonsDeLaDemande.de(RECUE, demande.nouveauxEvenements()).assignation()).isEmpty();
            demande.assigner("inf.roy", null, acte());
            demande.transiter(DemandeDeServiceTest.CYCLE, "PRENDRE_EN_CHARGE", null, acte());
            demande.declarerPremiereIntervention(RECUE.plus(Duration.ofHours(3)), acte());

            JalonsDeLaDemande jalons = JalonsDeLaDemande.de(RECUE, demande.nouveauxEvenements());

            assertThat(jalons.reception()).isEqualTo(RECUE);
            assertThat(jalons.assignation()).contains(MAINTENANT);
            assertThat(jalons.priseEnCharge()).contains(MAINTENANT);
            assertThat(jalons.premiereIntervention()).contains(RECUE.plus(Duration.ofHours(3)));
            assertThat(JalonsDeLaDemande.depuisLaReception(RECUE, jalons.premiereIntervention()))
                    .contains(Duration.ofHours(3));
            assertThat(JalonsDeLaDemande.depuisLaReception(RECUE, Optional.empty())).isEmpty();
        }

        @Test
        @DisplayName("moyenne, médiane et percentiles interpolés, en heures; une série vide n'a que des zéros")
        void statistiques() {
            StatistiquesDeDelais stats = StatistiquesDeDelais.de(List.of(Duration.ofHours(1), Duration.ofHours(2),
                    Duration.ofHours(3), Duration.ofHours(10)));

            assertThat(stats.nombre()).isEqualTo(4);
            assertThat(stats.moyenneHeures()).isEqualByComparingTo("4.0");
            assertThat(stats.medianeHeures()).isEqualByComparingTo("2.5");
            assertThat(stats.percentile75Heures()).isEqualByComparingTo("4.8");
            assertThat(stats.percentile90Heures()).isEqualByComparingTo("7.9");
            assertThat(StatistiquesDeDelais.de(List.of()).nombre()).isZero();
            assertThat(StatistiquesDeDelais.de(List.of()).medianeHeures()).isEqualByComparingTo(BigDecimal.ZERO);
            assertThat(StatistiquesDeDelais.de(List.of(Duration.ofMinutes(90))).percentile90Heures())
                    .isEqualByComparingTo("1.5");
        }
    }

    @Nested
    @DisplayName("Orientation (critère 2.4)")
    class Orientation {

        private final OrientationDeDemande.Proposition proposition =
                new OrientationDeDemande.Proposition("inf.roy", MAINTENANT);

        private OrientationDeDemande proposee() {
            return OrientationDeDemande.proposer(UUID.randomUUID(), recue(), new Destinataire.Equipe(AUTRE_EQUIPE),
                    "  Réside hors secteur ", proposition);
        }

        @Test
        @DisplayName("est proposée par l'équipe de la demande, puis reçoit une seule réponse")
        void reponseUnique() {
            OrientationDeDemande orientation = proposee();
            assertThat(orientation.statut()).isEqualTo(StatutDOrientation.PROPOSEE);
            assertThat(orientation.emettrice()).isEqualTo(EQUIPE);
            assertThat(orientation.motif()).isEqualTo("Réside hors secteur");
            assertThat(orientation.destinataire().type()).isEqualTo("EQUIPE");
            assertThat(orientation.reponseDonnee()).isEmpty();

            OrientationDeDemande acceptee = orientation.repondre(new OrientationDeDemande.Reponse(
                    StatutDOrientation.ACCEPTEE, "inf.cote", MAINTENANT, " "));
            assertThat(acceptee.statut()).isEqualTo(StatutDOrientation.ACCEPTEE);
            assertThat(acceptee.estEnAttenteDeReponse()).isFalse();
            assertThatThrownBy(() -> acceptee.repondre(new OrientationDeDemande.Reponse(StatutDOrientation.REFUSEE,
                    "inf.cote", MAINTENANT, "Non"))).isInstanceOf(RegleMetierViolee.class).hasMessageContaining("Acceptée");
            assertThatThrownBy(() -> orientation.repondre(null)).isInstanceOf(NullPointerException.class);
        }

        @Test
        @DisplayName("un refus ou un retrait exige un motif; une réponse dit qui, quand et quoi")
        void reponseMotivee() {
            assertThatThrownBy(() -> new OrientationDeDemande.Reponse(StatutDOrientation.REFUSEE, "a", MAINTENANT, null))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("motif");
            assertThatThrownBy(() -> new OrientationDeDemande.Reponse(StatutDOrientation.PROPOSEE, "a", MAINTENANT, "m"))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new OrientationDeDemande.Reponse(StatutDOrientation.RETIREE, null, MAINTENANT, "m"))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new OrientationDeDemande.Reponse(StatutDOrientation.RETIREE, " ", MAINTENANT, "m"))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new OrientationDeDemande.Reponse(StatutDOrientation.RETIREE, "a", null, "m"))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new OrientationDeDemande.Reponse(StatutDOrientation.REFUSEE, "a", MAINTENANT,
                    "x".repeat(513))).isInstanceOf(RegleMetierViolee.class);
            assertThat(new OrientationDeDemande.Reponse(StatutDOrientation.RETIREE, "a", MAINTENANT, " m ").motif())
                    .isEqualTo("m");
            assertThat(StatutDOrientation.REFUSEE.libelle()).isEqualTo("Refusée");
        }

        @Test
        @DisplayName("refuse une orientation vers sa propre équipe, sans motif, démesurée, ou d'une demande close")
        void forme() {
            DemandeDeService demande = recue();
            assertThatThrownBy(() -> OrientationDeDemande.proposer(UUID.randomUUID(), demande,
                    new Destinataire.Equipe(EQUIPE), "m", proposition)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> OrientationDeDemande.proposer(UUID.randomUUID(), demande,
                    new Destinataire.Equipe(AUTRE_EQUIPE), null, proposition)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> OrientationDeDemande.proposer(UUID.randomUUID(), demande,
                    new Destinataire.Equipe(AUTRE_EQUIPE), " ", proposition)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> OrientationDeDemande.proposer(UUID.randomUUID(), demande,
                    new Destinataire.Equipe(AUTRE_EQUIPE), "x".repeat(1001), proposition))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> OrientationDeDemande.proposer(UUID.randomUUID(), demande, null, "m", proposition))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new Destinataire.Equipe(null)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new OrientationDeDemande(UUID.randomUUID(), UUID.randomUUID(), null,
                    demande.usager(), EQUIPE, new Destinataire.Equipe(AUTRE_EQUIPE), "m", proposition, null))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new OrientationDeDemande(UUID.randomUUID(), UUID.randomUUID(),
                    demande.etablissement(), null, EQUIPE, new Destinataire.Equipe(AUTRE_EQUIPE), "m", proposition, null))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new OrientationDeDemande(UUID.randomUUID(), UUID.randomUUID(),
                    demande.etablissement(), demande.usager(), null, new Destinataire.Equipe(AUTRE_EQUIPE), "m",
                    proposition, null)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new OrientationDeDemande.Proposition(null, MAINTENANT))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new OrientationDeDemande.Proposition(" ", MAINTENANT))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new OrientationDeDemande.Proposition("a", null))
                    .isInstanceOf(RegleMetierViolee.class);
            DemandeDeService close = recue();
            close.transiter(DemandeDeServiceTest.CYCLE, "ANNULER", "Doublon", acte());
            assertThatThrownBy(() -> OrientationDeDemande.proposer(UUID.randomUUID(), close,
                    new Destinataire.Equipe(AUTRE_EQUIPE), "m", proposition)).isInstanceOf(RegleMetierViolee.class);
        }

        @Test
        @DisplayName("un commentaire est imputable, non vide et borné")
        void commentaire() {
            UUID orientation = UUID.randomUUID();
            assertThat(new CommentaireDOrientation(UUID.randomUUID(), orientation, "a", MAINTENANT, " Vu ").texte())
                    .isEqualTo("Vu");
            assertThatThrownBy(() -> new CommentaireDOrientation(UUID.randomUUID(), orientation, null, MAINTENANT, "t"))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new CommentaireDOrientation(UUID.randomUUID(), orientation, " ", MAINTENANT, "t"))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new CommentaireDOrientation(UUID.randomUUID(), orientation, "a", MAINTENANT, null))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new CommentaireDOrientation(UUID.randomUUID(), orientation, "a", MAINTENANT, " "))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new CommentaireDOrientation(UUID.randomUUID(), orientation, "a", MAINTENANT,
                    "x".repeat(1001))).isInstanceOf(RegleMetierViolee.class);
        }
    }

    @Nested
    @DisplayName("Liste d'attente (critère 2.5)")
    class ListeDAttente {

        private ChangementDePriorite.Auteur auteur() {
            return new ChangementDePriorite.Auteur(UUID.randomUUID(), "pilote", MAINTENANT.plus(Duration.ofDays(2)));
        }

        @Test
        @DisplayName("inscrit à la priorité de la demande, change de priorité avec motif, sort une fois")
        void parcours() {
            DemandeDeService demande = recue();
            InscriptionEnListeDAttente inscription = InscriptionEnListeDAttente.inscrire(UUID.randomUUID(), demande,
                    UUID.randomUUID(), "pilote", MAINTENANT);
            assertThat(inscription.priorite()).isEqualTo(REGULIERE);
            assertThat(inscription.estActive()).isTrue();
            assertThat(inscription.fiche().service()).isEqualTo(demande.rattachements().service());
            assertThat(inscription.nouveauxChangements().getFirst().estLInscription()).isTrue();

            assertThatThrownBy(() -> inscription.changerDePriorite(REGULIERE, "m", auteur()))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> inscription.changerDePriorite(URGENTE, null, auteur()))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> inscription.changerDePriorite(URGENTE, " ", auteur()))
                    .isInstanceOf(RegleMetierViolee.class);
            inscription.changerDePriorite(URGENTE, "Aidant épuisé", auteur());
            assertThat(inscription.nouveauxChangements()).hasSize(2);
            assertThat(inscription.nouveauxChangements().getLast().estLInscription()).isFalse();
            assertThat(inscription.delaiDAttente(MAINTENANT.plus(Duration.ofDays(10)))).isEqualTo(Duration.ofDays(10));

            Instant sortie = MAINTENANT.plus(Duration.ofDays(4));
            inscription.sortir(new InscriptionEnListeDAttente.Sortie("pilote", sortie, " Prise en charge "));
            assertThat(inscription.estActive()).isFalse();
            assertThat(inscription.sortie()).map(InscriptionEnListeDAttente.Sortie::motif).contains("Prise en charge");
            assertThat(inscription.delaiDAttente(MAINTENANT.plus(Duration.ofDays(30)))).isEqualTo(Duration.ofDays(4));
            assertThatThrownBy(() -> inscription.sortir(new InscriptionEnListeDAttente.Sortie("p", sortie, "m")))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("déjà sortie");
            assertThatThrownBy(() -> inscription.changerDePriorite(REGULIERE, "m", auteur()))
                    .isInstanceOf(RegleMetierViolee.class);
        }

        @Test
        @DisplayName("ne s'inscrit pas d'une demande close; un délai ne se compte jamais à rebours")
        void bornes() {
            DemandeDeService close = recue();
            close.transiter(DemandeDeServiceTest.CYCLE, "REFUSER", "Hors critères", acte());
            assertThatThrownBy(() -> InscriptionEnListeDAttente.inscrire(UUID.randomUUID(), close, UUID.randomUUID(),
                    "pilote", MAINTENANT)).isInstanceOf(RegleMetierViolee.class);
            InscriptionEnListeDAttente relue = InscriptionEnListeDAttente.reconstituer(
                    new InscriptionEnListeDAttente.Fiche(UUID.randomUUID(), UUID.randomUUID(), close.etablissement(),
                            close.usager(), close.rattachements().service(), EQUIPE, MAINTENANT, "pilote"),
                    URGENTE, null);
            assertThat(relue.delaiDAttente(RECUE)).isEqualTo(Duration.ZERO);
            assertThat(relue.nouveauxChangements()).isEmpty();
            assertThat(relue.identifiant()).isEqualTo(relue.fiche().identifiant());
        }

        @Test
        @DisplayName("une fiche, une sortie et un changement de priorité sont complets et imputables")
        void formes() {
            var service = recue().rattachements().service();
            var usager = recue().usager();
            var ici = recue().etablissement();
            assertThatThrownBy(() -> new InscriptionEnListeDAttente.Fiche(UUID.randomUUID(), UUID.randomUUID(), null,
                    usager, service, EQUIPE, MAINTENANT, "p")).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new InscriptionEnListeDAttente.Fiche(UUID.randomUUID(), UUID.randomUUID(), ici,
                    null, service, EQUIPE, MAINTENANT, "p")).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new InscriptionEnListeDAttente.Fiche(UUID.randomUUID(), UUID.randomUUID(), ici,
                    usager, null, EQUIPE, MAINTENANT, "p")).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new InscriptionEnListeDAttente.Fiche(UUID.randomUUID(), UUID.randomUUID(), ici,
                    usager, service, null, MAINTENANT, "p")).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new InscriptionEnListeDAttente.Fiche(UUID.randomUUID(), UUID.randomUUID(), ici,
                    usager, service, EQUIPE, MAINTENANT, null)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new InscriptionEnListeDAttente.Fiche(UUID.randomUUID(), UUID.randomUUID(), ici,
                    usager, service, EQUIPE, MAINTENANT, " ")).isInstanceOf(RegleMetierViolee.class);

            assertThatThrownBy(() -> new InscriptionEnListeDAttente.Sortie(null, MAINTENANT, "m"))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new InscriptionEnListeDAttente.Sortie(" ", MAINTENANT, "m"))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new InscriptionEnListeDAttente.Sortie("p", null, "m"))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new InscriptionEnListeDAttente.Sortie("p", MAINTENANT, null))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new InscriptionEnListeDAttente.Sortie("p", MAINTENANT, " "))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new InscriptionEnListeDAttente.Sortie("p", MAINTENANT, "x".repeat(513)))
                    .isInstanceOf(RegleMetierViolee.class);

            assertThatThrownBy(() -> new ChangementDePriorite(UUID.randomUUID(), REGULIERE, URGENTE, null, MAINTENANT,
                    "m")).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new ChangementDePriorite(UUID.randomUUID(), REGULIERE, URGENTE, " ", MAINTENANT,
                    "m")).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new ChangementDePriorite(UUID.randomUUID(), REGULIERE, URGENTE, "a", MAINTENANT,
                    " ")).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new ChangementDePriorite(UUID.randomUUID(), REGULIERE, URGENTE, "a", MAINTENANT,
                    "x".repeat(513))).isInstanceOf(RegleMetierViolee.class);
            assertThat(new ChangementDePriorite(UUID.randomUUID(), null, URGENTE, "a", MAINTENANT, null).motif()).isNull();
        }
    }
}
