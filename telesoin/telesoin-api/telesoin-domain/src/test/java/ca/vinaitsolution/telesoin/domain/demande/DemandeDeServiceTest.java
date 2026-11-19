package ca.vinaitsolution.telesoin.domain.demande;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.cyclevie.CycleDeVieInvalide;
import ca.vinaitsolution.telesoin.domain.cyclevie.DefinitionDeCycleDeVie;
import ca.vinaitsolution.telesoin.domain.cyclevie.EtatDuCycle;
import ca.vinaitsolution.telesoin.domain.cyclevie.PositionDansLeCycle;
import ca.vinaitsolution.telesoin.domain.cyclevie.TransitionDuCycle;
import ca.vinaitsolution.telesoin.domain.demande.EvenementDeDemande.Nature;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

@DisplayName("Demande de services (critères 2.1 à 2.4, ADR-0029)")
class DemandeDeServiceTest {

    static final IdentifiantEtablissement ICI = IdentifiantEtablissement.capitaleNationale();
    static final Instant RECUE = Instant.parse("2027-02-01T14:00:00Z");
    static final Instant MAINTENANT = Instant.parse("2027-02-02T15:00:00Z");
    static final IdentifiantValeur SOINS = new IdentifiantValeur(new UUID(1, 1));
    static final IdentifiantValeur HOPITAL = new IdentifiantValeur(new UUID(1, 2));
    static final IdentifiantValeur REGULIERE = new IdentifiantValeur(new UUID(1, 3));
    static final IdentifiantValeur URGENTE = new IdentifiantValeur(new UUID(1, 4));
    static final IdentifiantEquipe EQUIPE = new IdentifiantEquipe(new UUID(2, 1));
    static final IdentifiantEquipe AUTRE_EQUIPE = new IdentifiantEquipe(new UUID(2, 2));
    static final IdentifiantUsager USAGER = new IdentifiantUsager(new UUID(3, 1));
    static final DefinitionDeCycleDeVie CYCLE = DefinitionDeCycleDeVie.publier(CycleDeVieDesDemandes.DECLARATION,
            CycleDeVieDesDemandes.DECLARATION.parDefaut(),
            new DefinitionDeCycleDeVie.Publication(1, "plateforme", RECUE, permission -> true));

    private static final AtomicLong LIGNES = new AtomicLong();

    static DemandeDeService.Acte acte() {
        return new DemandeDeService.Acte(new UUID(9, LIGNES.incrementAndGet()), "inf.gagnon", MAINTENANT);
    }

    static DemandeDeService.Reception reception(Instant echeance, String manquants) {
        return new DemandeDeService.Reception(new UUID(4, LIGNES.incrementAndGet()), USAGER, ICI,
                new DemandeDeService.Rattachements(SOINS, Optional.empty(), Optional.of(" gaspe "), HOPITAL),
                new DemandeDeService.Priorisation(REGULIERE, echeance), "  Soins de plaie à domicile  ", manquants,
                EQUIPE, RECUE);
    }

    static DemandeDeService recue() {
        return DemandeDeService.recevoir(reception(null, null), CYCLE, acte());
    }

    static DemandeDeService enTraitement() {
        DemandeDeService demande = recue();
        demande.transiter(CYCLE, "PRENDRE_EN_CHARGE", null, acte());
        return demande;
    }

    static DemandeDeService fermee() {
        DemandeDeService demande = enTraitement();
        demande.transiter(CYCLE, "FERMER", "Objectifs atteints", acte());
        return demande;
    }

    @Nested
    @DisplayName("Réception")
    class Reception {

        @Test
        @DisplayName("reçoit dans l'état initial du cycle, en retient la version, et consigne le jalon de réception")
        void recoit() {
            DemandeDeService demande = DemandeDeService.recevoir(reception(RECUE.plus(Duration.ofDays(5)),
                    " Rapport du médecin "), CYCLE, acte());

            assertThat(demande.nature()).isEqualTo(NatureDeDemande.NOUVELLE);
            assertThat(demande.position()).isEqualTo(new PositionDansLeCycle("RECUE", 1));
            assertThat(demande.objet()).isEqualTo("Soins de plaie à domicile");
            assertThat(demande.rattachements().territoire()).contains("GASPE");
            assertThat(demande.elementsManquants()).contains("Rapport du médecin");
            assertThat(demande.estIncomplete()).isTrue();
            assertThat(demande.echeance()).contains(RECUE.plus(Duration.ofDays(5)));
            assertThat(demande.intervenant()).isEmpty();
            assertThat(demande.premiereInterventionA()).isEmpty();
            assertThat(demande.usager()).isEqualTo(USAGER);
            assertThat(demande.etablissement()).isEqualTo(ICI);
            assertThat(demande.equipe()).isEqualTo(EQUIPE);
            assertThat(demande.priorite()).isEqualTo(REGULIERE);
            assertThat(demande.recueA()).isEqualTo(RECUE);
            EvenementDeDemande reception = demande.nouveauxEvenements().getFirst();
            assertThat(reception.nature()).isEqualTo(Nature.RECEPTION);
            assertThat(reception.survenueA()).as("le fait date de la réception").isEqualTo(RECUE);
            assertThat(reception.imputation().consigneA()).as("l'inscription date de la saisie").isEqualTo(MAINTENANT);
            assertThat(reception.auteur()).isEqualTo("inf.gagnon");
        }

        @Test
        @DisplayName("une demande se reçoit au plus tard quand on la consigne")
        void pasDansLeFutur() {
            DemandeDeService.Reception future = new DemandeDeService.Reception(UUID.randomUUID(), USAGER, ICI,
                    reception(null, null).rattachements(), new DemandeDeService.Priorisation(REGULIERE, null), "Objet",
                    null, EQUIPE, MAINTENANT.plusSeconds(1));
            DemandeDeService.Reception sansDate = new DemandeDeService.Reception(UUID.randomUUID(), USAGER, ICI,
                    reception(null, null).rattachements(), new DemandeDeService.Priorisation(REGULIERE, null), "Objet",
                    null, EQUIPE, null);

            assertThatThrownBy(() -> DemandeDeService.recevoir(future, CYCLE, acte()))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("au plus tard");
            assertThatThrownBy(() -> DemandeDeService.recevoir(sansDate, CYCLE, acte()))
                    .isInstanceOf(RegleMetierViolee.class);
        }

        @Test
        @DisplayName("refuse une demande sans usager, sans établissement, sans équipe, sans objet ou à l'objet démesuré")
        void obligatoires() {
            var rattachements = reception(null, null).rattachements();
            var priorisation = new DemandeDeService.Priorisation(REGULIERE, null);
            assertThatThrownBy(() -> DemandeDeService.recevoir(new DemandeDeService.Reception(UUID.randomUUID(), null,
                    ICI, rattachements, priorisation, "Objet", null, EQUIPE, RECUE), CYCLE, acte()))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("usager");
            assertThatThrownBy(() -> DemandeDeService.recevoir(new DemandeDeService.Reception(UUID.randomUUID(),
                    USAGER, null, rattachements, priorisation, "Objet", null, EQUIPE, RECUE), CYCLE, acte()))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> DemandeDeService.recevoir(new DemandeDeService.Reception(UUID.randomUUID(),
                    USAGER, ICI, rattachements, priorisation, "Objet", null, null, RECUE), CYCLE, acte()))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("équipe");
            assertThatThrownBy(() -> DemandeDeService.recevoir(new DemandeDeService.Reception(UUID.randomUUID(),
                    USAGER, ICI, rattachements, priorisation, null, null, EQUIPE, RECUE), CYCLE, acte()))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("objet");
            assertThatThrownBy(() -> DemandeDeService.recevoir(new DemandeDeService.Reception(UUID.randomUUID(),
                    USAGER, ICI, rattachements, priorisation, " ", null, EQUIPE, RECUE), CYCLE, acte()))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> DemandeDeService.recevoir(new DemandeDeService.Reception(UUID.randomUUID(),
                    USAGER, ICI, rattachements, priorisation, "x".repeat(2001), null, EQUIPE, RECUE), CYCLE, acte()))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("2000");
            assertThatThrownBy(() -> DemandeDeService.recevoir(new DemandeDeService.Reception(UUID.randomUUID(),
                    USAGER, ICI, rattachements, priorisation, "Objet", "x".repeat(1001), EQUIPE, RECUE), CYCLE,
                    acte())).isInstanceOf(RegleMetierViolee.class).hasMessageContaining("1000");
        }

        @Test
        @DisplayName("l'échéance suit la réception, et la priorité est obligatoire")
        void echeanceEtPriorite() {
            assertThatThrownBy(() -> DemandeDeService.recevoir(reception(RECUE, null), CYCLE, acte()))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("échéance");
            assertThatThrownBy(() -> new DemandeDeService.Priorisation(null, null))
                    .isInstanceOf(RegleMetierViolee.class);
        }

        @Test
        @DisplayName("le service et la provenance sont exigés; programme et territoire facultatifs")
        void rattachements() {
            assertThatThrownBy(() -> new DemandeDeService.Rattachements(null, null, null, HOPITAL))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new DemandeDeService.Rattachements(SOINS, null, null, null))
                    .isInstanceOf(RegleMetierViolee.class);
            var vides = new DemandeDeService.Rattachements(SOINS, null, null, HOPITAL);
            assertThat(vides.programme()).isEmpty();
            assertThat(vides.territoire()).isEmpty();
            assertThat(new DemandeDeService.Rattachements(SOINS, Optional.of(URGENTE), Optional.of("  "), HOPITAL)
                    .territoire()).isEmpty();
        }

        @Test
        @DisplayName("se reconstitue telle qu'elle a été enregistrée, sans ligne d'historique nouvelle")
        void reconstitue() {
            DemandeDeService relue = DemandeDeService.reconstituer(reception(null, null),
                    new DemandeDeService.EtatPersiste(new DemandeDeService.Priorisation(URGENTE, MAINTENANT), EQUIPE,
                            "inf.roy", "Carte", NatureDeDemande.EN_COURS, new PositionDansLeCycle("EN_TRAITEMENT", 1),
                            RECUE));

            assertThat(relue.priorite()).isEqualTo(URGENTE);
            assertThat(relue.intervenant()).contains("inf.roy");
            assertThat(relue.premiereInterventionA()).contains(RECUE);
            assertThat(relue.nouveauxEvenements()).isEmpty();
        }
    }

    @Nested
    @DisplayName("Cycle de vie (critère 2.2)")
    class Cycle {

        @Test
        @DisplayName("prend en charge, suspend, reprend, ferme et rouvre, chaque pas à l'historique")
        void parcours() {
            DemandeDeService demande = recue();
            demande.transiter(CYCLE, "PRENDRE_EN_CHARGE", null, acte());
            demande.transiter(CYCLE, "SUSPENDRE", "Usager hospitalisé", acte());
            assertThat(demande.nature()).isEqualTo(NatureDeDemande.EN_ATTENTE);
            demande.transiter(CYCLE, "REPRENDRE", null, acte());
            demande.transiter(CYCLE, "FERMER", "Objectifs atteints", acte());
            assertThat(demande.nature().estClose()).isTrue();
            demande.transiter(CYCLE, "ROUVRIR", "Nouvelle plaie", acte());

            assertThat(demande.nature()).isEqualTo(NatureDeDemande.EN_COURS);
            assertThat(demande.nouveauxEvenements()).extracting(EvenementDeDemande::transition)
                    .containsExactly(null, "PRENDRE_EN_CHARGE", "SUSPENDRE", "REPRENDRE", "FERMER", "ROUVRIR");
            assertThat(demande.nouveauxEvenements().get(2).motif()).isEqualTo("Usager hospitalisé");
            assertThat(demande.nouveauxEvenements().get(1).estUnePriseEnCharge()).isTrue();
        }

        @Test
        @DisplayName("refuse une transition sans le motif exigé, et une transition d'une autre version")
        void motifEtVersion() {
            DemandeDeService demande = recue();
            assertThatThrownBy(() -> demande.transiter(CYCLE, "REFUSER", " ", acte()))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("Refuser");
            DefinitionDeCycleDeVie autre = new DefinitionDeCycleDeVie("demande", 2, CYCLE.contenu(), "admin", RECUE);
            assertThatThrownBy(() -> demande.transiter(autre, "PRENDRE_EN_CHARGE", null, acte()))
                    .isInstanceOf(CycleDeVieInvalide.class).hasMessageContaining("version 1");
            assertThat(demande.nouveauxEvenements()).hasSize(1);
        }

        @Test
        @DisplayName("exige un motif pour suspendre, clore ou rouvrir, même quand le cycle configuré ne l'exige pas")
        void motifToujoursExigeAuxGestesQuiEcartent() {
            DefinitionDeCycleDeVie laxiste = sansMotif();
            DemandeDeService demande = DemandeDeService.recevoir(reception(null, null), laxiste, acte());

            assertThatThrownBy(() -> demande.transiter(laxiste, "SUSPENDRE", null, acte()))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> demande.transiter(laxiste, "FERMER", null, acte()))
                    .isInstanceOf(RegleMetierViolee.class);
            demande.transiter(laxiste, "PRENDRE", null, acte());
            demande.transiter(laxiste, "FERMER", "Fin des services", acte());
            assertThatThrownBy(() -> demande.transiter(laxiste, "ROUVRIR", null, acte()))
                    .isInstanceOf(RegleMetierViolee.class);
            demande.transiter(laxiste, "ROUVRIR", "Retour à domicile", acte());
            assertThat(demande.nature()).isEqualTo(NatureDeDemande.EN_COURS);
        }

        private DefinitionDeCycleDeVie sansMotif() {
            String p = CycleDeVieDesDemandes.PERMISSION;
            return DefinitionDeCycleDeVie.publier(CycleDeVieDesDemandes.DECLARATION,
                    new DefinitionDeCycleDeVie.Contenu("R", List.of(new EtatDuCycle("R", "Reçue", "NOUVELLE"),
                            new EtatDuCycle("C", "En cours", "EN_COURS"), new EtatDuCycle("S", "Suspendue", "EN_ATTENTE"),
                            new EtatDuCycle("F", "Fermée", "FERMEE"), new EtatDuCycle("A", "Annulée", "ANNULEE")),
                            List.of(new TransitionDuCycle("PRENDRE", "Prendre", "R", "C", p, false),
                                    new TransitionDuCycle("SUSPENDRE", "Suspendre", "R", "S", p, false),
                                    new TransitionDuCycle("REPRENDRE", "Reprendre", "S", "C", p, false),
                                    new TransitionDuCycle("FERMER", "Fermer", "R", "F", p, false),
                                    new TransitionDuCycle("FERMER", "Fermer", "C", "F", p, false),
                                    new TransitionDuCycle("ROUVRIR", "Rouvrir", "F", "C", p, false),
                                    new TransitionDuCycle("ANNULER", "Annuler", "R", "A", p, false))),
                    new DefinitionDeCycleDeVie.Publication(1, "admin", RECUE, permission -> true));
        }
    }

    @Nested
    @DisplayName("Assignation, priorité, échéance, complétude")
    class Gestes {

        @Test
        @DisplayName("assigne sans motif la première fois; réassigne avec motif; rend à l'équipe")
        void assigner() {
            DemandeDeService demande = recue();
            demande.assigner("inf.roy", null, acte());
            assertThatThrownBy(() -> demande.assigner("inf.roy", "Pareil", acte()))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("déjà confiée");
            assertThatThrownBy(() -> demande.assigner("inf.cote", " ", acte()))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("motif");
            demande.assigner("inf.cote", "Congé de maladie", acte());
            demande.assigner(null, "Retour à l'équipe", acte());

            assertThat(demande.intervenant()).isEmpty();
            List<EvenementDeDemande> lignes = demande.nouveauxEvenements();
            assertThat(lignes.get(1).estUneAssignation()).isTrue();
            assertThat(lignes.get(2).changement()).isEqualTo(new EvenementDeDemande.Changement("inf.roy", "inf.cote"));
            assertThat(lignes.get(3).estUneAssignation()).as("rendre à l'équipe n'est pas un jalon").isFalse();
        }

        @Test
        @DisplayName("change la priorité avec motif, jamais pour la même")
        void prioriser() {
            DemandeDeService demande = recue();
            assertThatThrownBy(() -> demande.prioriser(REGULIERE, "Même", acte()))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("déjà");
            assertThatThrownBy(() -> demande.prioriser(URGENTE, null, acte()))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("motif");
            demande.prioriser(URGENTE, "Plaie infectée", acte());

            assertThat(demande.priorite()).isEqualTo(URGENTE);
            assertThat(demande.nouveauxEvenements().getLast().changement())
                    .isEqualTo(new EvenementDeDemande.Changement(REGULIERE.valeur().toString(),
                            URGENTE.valeur().toString()));
        }

        @Test
        @DisplayName("fixe, reporte et retire l'échéance avec motif")
        void reporter() {
            DemandeDeService demande = recue();
            Instant echeance = RECUE.plus(Duration.ofDays(3));
            assertThatThrownBy(() -> demande.reporter(null, "Rien", acte()))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("déjà");
            assertThatThrownBy(() -> demande.reporter(echeance, null, acte()))
                    .isInstanceOf(RegleMetierViolee.class);
            demande.reporter(echeance, "Délai du programme", acte());
            assertThat(demande.echeance()).contains(echeance);
            demande.reporter(null, "Échéance levée", acte());
            assertThat(demande.echeance()).isEmpty();
            assertThat(demande.nouveauxEvenements().getLast().changement().avant()).isEqualTo(echeance.toString());
        }

        @Test
        @DisplayName("note puis lève les éléments manquants")
        void completer() {
            DemandeDeService demande = recue();
            assertThatThrownBy(() -> demande.completer("  ", acte())).isInstanceOf(RegleMetierViolee.class);
            demande.completer("Ordonnance", acte());
            assertThat(demande.estIncomplete()).isTrue();
            demande.completer(null, acte());
            assertThat(demande.estIncomplete()).isFalse();
            assertThat(demande.nouveauxEvenements().getLast().nature()).isEqualTo(Nature.COMPLETUDE);
        }

        @Test
        @DisplayName("une demande close n'est plus assignée, priorisée, reportée, complétée ni orientée")
        void closeFigee() {
            DemandeDeService demande = fermee();
            assertThatThrownBy(() -> demande.assigner("inf.roy", null, acte())).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> demande.prioriser(URGENTE, "m", acte())).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> demande.reporter(MAINTENANT, "m", acte())).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> demande.completer("x", acte())).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> demande.confierA(AUTRE_EQUIPE, "m", acte())).isInstanceOf(RegleMetierViolee.class);
        }

        @Test
        @DisplayName("confie la demande à une autre équipe, sans son intervenant")
        void confier() {
            DemandeDeService demande = recue();
            demande.assigner("inf.roy", null, acte());
            assertThatThrownBy(() -> demande.confierA(EQUIPE, "m", acte())).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> demande.confierA(null, "m", acte())).isInstanceOf(RegleMetierViolee.class);
            demande.confierA(AUTRE_EQUIPE, "Secteur de résidence", acte());

            assertThat(demande.equipe()).isEqualTo(AUTRE_EQUIPE);
            assertThat(demande.intervenant()).isEmpty();
            assertThat(demande.nouveauxEvenements().getLast().nature()).isEqualTo(Nature.ORIENTATION);
        }
    }

    @Nested
    @DisplayName("Première intervention (critère 2.3)")
    class PremiereIntervention {

        @Test
        @DisplayName("se déclare une fois, entre la réception et maintenant, datée du fait")
        void declarer() {
            DemandeDeService demande = recue();
            Instant visite = RECUE.plus(Duration.ofHours(20));
            assertThatThrownBy(() -> demande.declarerPremiereIntervention(null, acte()))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> demande.declarerPremiereIntervention(RECUE.minusSeconds(1), acte()))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> demande.declarerPremiereIntervention(MAINTENANT.plusSeconds(1), acte()))
                    .isInstanceOf(RegleMetierViolee.class);
            demande.declarerPremiereIntervention(visite, acte());

            assertThat(demande.premiereInterventionA()).contains(visite);
            assertThat(demande.nouveauxEvenements().getLast().survenueA()).isEqualTo(visite);
            assertThatThrownBy(() -> demande.declarerPremiereIntervention(visite, acte()))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("déjà");
        }

        @Test
        @DisplayName("une demande annulée n'a pas d'intervention; une demande fermée peut encore la déclarer")
        void annulee() {
            DemandeDeService annulee = recue();
            annulee.transiter(CYCLE, "ANNULER", "Doublon", acte());
            assertThatThrownBy(() -> annulee.declarerPremiereIntervention(RECUE, acte()))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("annulée");
            DemandeDeService fermee = fermee();
            fermee.declarerPremiereIntervention(RECUE, acte());
            assertThat(fermee.premiereInterventionA()).contains(RECUE);
        }
    }

    @Nested
    @DisplayName("File de travail (critère 2.1)")
    class File {

        @Test
        @DisplayName("chaque catégorie est une règle calculée sur les demandes ouvertes")
        void categories() {
            DemandeDeService nouvelle = DemandeDeService.recevoir(reception(RECUE.plusSeconds(60), "Ordonnance"),
                    CYCLE, acte());
            assertThat(nouvelle.relevDe(CategorieDeFile.OUVERTES, MAINTENANT, false)).isTrue();
            assertThat(nouvelle.relevDe(CategorieDeFile.NOUVELLES, MAINTENANT, false)).isTrue();
            assertThat(nouvelle.relevDe(CategorieDeFile.URGENTES, MAINTENANT, false)).isFalse();
            assertThat(nouvelle.relevDe(CategorieDeFile.URGENTES, MAINTENANT, true)).isTrue();
            assertThat(nouvelle.relevDe(CategorieDeFile.INCOMPLETES, MAINTENANT, false)).isTrue();
            assertThat(nouvelle.relevDe(CategorieDeFile.ASSIGNEES, MAINTENANT, false)).isFalse();
            assertThat(nouvelle.relevDe(CategorieDeFile.EN_ATTENTE, MAINTENANT, false)).isFalse();
            assertThat(nouvelle.relevDe(CategorieDeFile.ECHUES, MAINTENANT, false)).isTrue();
            assertThat(nouvelle.relevDe(CategorieDeFile.ECHUES, RECUE, false)).isFalse();

            DemandeDeService suivie = enTraitement();
            suivie.assigner("inf.roy", null, acte());
            suivie.transiter(CYCLE, "SUSPENDRE", "Hospitalisation", acte());
            assertThat(suivie.relevDe(CategorieDeFile.NOUVELLES, MAINTENANT, false)).isFalse();
            assertThat(suivie.relevDe(CategorieDeFile.ASSIGNEES, MAINTENANT, false)).isTrue();
            assertThat(suivie.relevDe(CategorieDeFile.EN_ATTENTE, MAINTENANT, false)).isTrue();
            assertThat(suivie.relevDe(CategorieDeFile.ECHUES, MAINTENANT, false)).as("sans échéance").isFalse();
            assertThat(suivie.estEchueA(MAINTENANT)).isFalse();

            DemandeDeService close = DemandeDeService.recevoir(reception(RECUE.plusSeconds(60), null), CYCLE, acte());
            close.transiter(CYCLE, "REFUSER", "Hors critères", acte());
            assertThat(close.relevDe(CategorieDeFile.OUVERTES, MAINTENANT, true)).isFalse();
            assertThat(close.estEchueA(MAINTENANT)).as("une demande close n'est plus échue").isFalse();
        }
    }
}
