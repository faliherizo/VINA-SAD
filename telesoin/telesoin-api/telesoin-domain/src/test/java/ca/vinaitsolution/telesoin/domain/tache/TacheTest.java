package ca.vinaitsolution.telesoin.domain.tache;

import static ca.vinaitsolution.telesoin.domain.tache.CycleDEssaiDesTaches.CYCLE;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.cyclevie.CycleDeVieInvalide;
import ca.vinaitsolution.telesoin.domain.cyclevie.DefinitionDeCycleDeVie;
import ca.vinaitsolution.telesoin.domain.cyclevie.EtatDuCycle;
import ca.vinaitsolution.telesoin.domain.cyclevie.PositionDansLeCycle;
import ca.vinaitsolution.telesoin.domain.cyclevie.TransitionDuCycle;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/**
 * Invariantes de la tâche de suivi (section 8 de l'avis, décision AD-25).
 *
 * <p>Deux propriétés portent tout le reste : une tâche a toujours un porteur, et une tâche ne
 * disparaît jamais sans motif. Les tests ci-dessous les éprouvent par leurs violations, seule façon
 * de vérifier qu'une règle refuse effectivement quelque chose.
 */
@DisplayName("Tâche de suivi")
class TacheTest {

    private static final IdentifiantUsager USAGER =
            IdentifiantUsager.de("11111111-1111-4111-8111-111111111111");
    private static final IdentifiantEtablissement SQ_CN =
            IdentifiantEtablissement.capitaleNationale();
    private static final Instant MAINTENANT = Instant.parse("2026-08-18T12:00:00Z");
    private static final Instant DEMAIN = MAINTENANT.plus(Duration.ofDays(1));

    /** La note qui documente une réalisation faite à cet instant (Devis 5.7). */
    static NoteDeRealisation fait(Instant a) {
        return new NoteDeRealisation("Usager joint, rendez-vous confirmé", 15, a);
    }

    private static Tache ouvrir(String assigneA, IdentifiantEquipe equipe) {
        return Tache.ouvrir(new Tache.Ouverture(USAGER, SQ_CN, "Rappeler l'usager", DEMAIN,
                assigneA, equipe, OrigineTache.MANUELLE, null, "inf.tremblay"), CYCLE, MAINTENANT);
    }

    @Nested
    @DisplayName("Ouverture")
    class Ouverture {

        @Test
        @DisplayName("porte son origine, son auteur et son échéance")
        void ouvertureNominale() {
            Tache tache = ouvrir("inf.tremblay", null);

            assertThat(tache.etat()).isEqualTo(EtatTache.A_FAIRE);
            assertThat(tache.origine()).isEqualTo(OrigineTache.MANUELLE);
            assertThat(tache.assigneA()).contains("inf.tremblay");
            assertThat(tache.equipeAssignee()).isEmpty();
            assertThat(tache.faitDeclencheur()).isEmpty();
            assertThat(tache.creePar()).isEqualTo("inf.tremblay");
            assertThat(tache.creeeA()).isEqualTo(MAINTENANT);
            assertThat(tache.identifiant()).isNotNull();
            assertThat(tache.usager()).isEqualTo(USAGER);
            assertThat(tache.etablissement()).isEqualTo(SQ_CN);
        }

        @Test
        @DisplayName("accepte une équipe comme porteur à défaut d'intervenant nommé")
        void porteeParUneEquipe() {
            IdentifiantEquipe equipe = new IdentifiantEquipe(UUID.randomUUID());

            Tache tache = ouvrir(null, equipe);

            assertThat(tache.assigneA()).isEmpty();
            assertThat(tache.equipeAssignee()).contains(equipe);
        }

        @Test
        @DisplayName("refuse une tâche sans porteur : personne ne la ferait")
        void refuseSansPorteur() {
            assertThatThrownBy(() -> ouvrir(null, null))
                    .isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("intervenant ou, à défaut, par une équipe");
            assertThatThrownBy(() -> ouvrir("   ", null))
                    .isInstanceOf(RegleMetierViolee.class);
        }

        @Test
        @DisplayName("refuse une tâche sans échéance : elle ne remonterait jamais dans la file")
        void refuseSansEcheance() {
            assertThatThrownBy(() -> Tache.ouvrir(new Tache.Ouverture(USAGER, SQ_CN, "Sans date",
                    null, "inf.tremblay", null, OrigineTache.MANUELLE, null, "inf.tremblay"), CYCLE,
                    MAINTENANT))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("échéance");
        }

        @Test
        @DisplayName("refuse une tâche sans usager, sans établissement ou sans auteur")
        void refuseLesChampsManquants() {
            assertThatThrownBy(() -> Tache.ouvrir(new Tache.Ouverture(null, SQ_CN, "X", DEMAIN,
                    "a", null, OrigineTache.MANUELLE, null, "auteur"), CYCLE, MAINTENANT))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> Tache.ouvrir(new Tache.Ouverture(USAGER, null, "X", DEMAIN,
                    "a", null, OrigineTache.MANUELLE, null, "auteur"), CYCLE, MAINTENANT))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> Tache.ouvrir(new Tache.Ouverture(USAGER, SQ_CN, "X", DEMAIN,
                    "a", null, OrigineTache.MANUELLE, null, " "), CYCLE, MAINTENANT))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("imputable");
        }

        @Test
        @DisplayName("refuse un libellé vide ou démesuré")
        void libelleBorne() {
            assertThatThrownBy(() -> Tache.ouvrir(new Tache.Ouverture(USAGER, SQ_CN, " ", DEMAIN,
                    "a", null, OrigineTache.MANUELLE, null, "auteur"), CYCLE, MAINTENANT))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("libellé");

            assertThatThrownBy(() -> Tache.ouvrir(new Tache.Ouverture(USAGER, SQ_CN,
                    "x".repeat(501), DEMAIN, "a", null, OrigineTache.MANUELLE, null, "auteur"), CYCLE,
                    MAINTENANT))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("500 caractères");
        }

        @Test
        @DisplayName("retombe sur l'origine manuelle lorsqu'aucune n'est précisée")
        void origineParDefaut() {
            Tache tache = Tache.ouvrir(new Tache.Ouverture(USAGER, SQ_CN, "X", DEMAIN,
                    "inf.tremblay", null, null, null, "inf.tremblay"), CYCLE, MAINTENANT);

            assertThat(tache.origine()).isEqualTo(OrigineTache.MANUELLE);
        }

        @Test
        @DisplayName("conserve le fait qui l'a déclenchée, pour permettre le dédoublonnage")
        void conserveLeFait() {
            UUID alerte = UUID.randomUUID();

            Tache tache = Tache.ouvrir(new Tache.Ouverture(USAGER, SQ_CN, "Traiter", DEMAIN,
                    "inf.tremblay", null, OrigineTache.ALERTE, alerte, "inf.tremblay"), CYCLE, MAINTENANT);

            assertThat(tache.faitDeclencheur()).contains(alerte);
            assertThat(tache.origine().libelle()).isEqualTo("Dérivée d'une alerte");
        }
    }

    @Nested
    @DisplayName("Cycle de vie")
    class CycleDeVie {

        @Test
        @DisplayName("démarre puis s'achève, en consignant son auteur de clôture")
        void nominal() {
            Tache tache = ouvrir("inf.tremblay", null);

            tache.transiter(CYCLE, new Tache.Passage("DEMARRER", null, "essai", java.time.Instant.EPOCH));
            assertThat(tache.etat()).isEqualTo(EtatTache.EN_COURS);

            tache.transiter(CYCLE, new Tache.Passage("TERMINER", null, "inf.lavoie", DEMAIN, fait(DEMAIN)));
            assertThat(tache.etat()).isEqualTo(EtatTache.FAITE);
            assertThat(tache.cloturePar()).contains("inf.lavoie");
            assertThat(tache.clotureeA()).contains(DEMAIN);
            assertThat(tache.motifDeCloture()).isEmpty();
        }

        @Test
        @DisplayName("s'annule avec un motif, jamais sans")
        void annulation() {
            Tache tache = ouvrir("inf.tremblay", null);

            assertThatThrownBy(() -> tache.transiter(CYCLE, new Tache.Passage("ANNULER","  ", "inf.tremblay", MAINTENANT)))
                    .isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("écarté ou oublié");
            assertThatThrownBy(() -> tache.transiter(CYCLE, new Tache.Passage("ANNULER",null, "inf.tremblay", MAINTENANT)))
                    .isInstanceOf(RegleMetierViolee.class);

            tache.transiter(CYCLE, new Tache.Passage("ANNULER","  Usager rappelé entre-temps  ", "inf.tremblay", MAINTENANT));

            assertThat(tache.etat()).isEqualTo(EtatTache.ANNULEE);
            assertThat(tache.motifDeCloture()).contains("Usager rappelé entre-temps");
        }

        @Test
        @DisplayName("ne se rouvre pas une fois terminale")
        void etatTerminal() {
            Tache faite = ouvrir("inf.tremblay", null);
            faite.transiter(CYCLE, new Tache.Passage("TERMINER", null, "inf.tremblay", MAINTENANT, fait(MAINTENANT)));

            assertThatThrownBy(() -> faite.transiter(CYCLE, new Tache.Passage("DEMARRER", null, "essai", MAINTENANT)))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("n'est pas possible depuis « Faite »");
            assertThatThrownBy(() -> faite.transiter(CYCLE, new Tache.Passage("TERMINER", null, "inf.tremblay", MAINTENANT, fait(MAINTENANT))))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> faite.transiter(CYCLE, new Tache.Passage("ANNULER","Trop tard", "inf.tremblay", MAINTENANT)))
                    .isInstanceOf(RegleMetierViolee.class);

            Tache annulee = ouvrir("inf.tremblay", null);
            annulee.transiter(CYCLE, new Tache.Passage("ANNULER","Sans objet", "inf.tremblay", MAINTENANT));
            assertThatThrownBy(() -> annulee.transiter(CYCLE, new Tache.Passage("DEMARRER", null, "essai", MAINTENANT)))
                    .isInstanceOf(RegleMetierViolee.class);
        }

        @Test
        @DisplayName("se réassigne et se reporte")
        void reassignationEtReport() {
            Tache tache = ouvrir("inf.tremblay", null);

            tache.reassigner(new Tache.Reassignation("inf.lavoie", null, "inf.tremblay", MAINTENANT), false);
            assertThat(tache.assigneA()).contains("inf.lavoie");

            Instant apres = DEMAIN.plus(Duration.ofDays(3));
            tache.reporterA(apres);
            assertThat(tache.echeance()).isEqualTo(apres);

            tache.renommer("Nouveau libellé");
            assertThat(tache.libelle()).isEqualTo("Nouveau libellé");
        }

        @Test
        @DisplayName("est en retard dès que son échéance est passée, jamais une fois close")
        void retard() {
            Tache tache = ouvrir("inf.tremblay", null);

            assertThat(tache.estEnRetardA(MAINTENANT)).isFalse();
            assertThat(tache.estEnRetardA(DEMAIN.plus(Duration.ofHours(1)))).isTrue();

            tache.transiter(CYCLE, new Tache.Passage("TERMINER", null, "inf.tremblay", DEMAIN, fait(DEMAIN)));
            assertThat(tache.estEnRetardA(DEMAIN.plus(Duration.ofDays(10))))
                    .as("une tâche faite n'est plus en retard, elle est faite")
                    .isFalse();
        }

        @Test
        @DisplayName("se reconstitue depuis la persistance dans son état exact")
        void reconstitution() {
            UUID identifiant = UUID.randomUUID();
            IdentifiantEquipe equipe = new IdentifiantEquipe(UUID.randomUUID());

            Tache tache = Tache.reconstituer(identifiant, USAGER, SQ_CN, OrigineTache.PARC,
                    null, "magasin", MAINTENANT,
                    new Tache.EtatPersisteTache(EtatTache.ANNULEE, new PositionDansLeCycle(EtatTache.ANNULEE.name(), 1), "Récupérer l'appareil", DEMAIN,
                            null, equipe, new Tache.Cloture("Appareil rendu", "magasin", DEMAIN)));

            assertThat(tache.identifiant()).isEqualTo(identifiant);
            assertThat(tache.etat()).isEqualTo(EtatTache.ANNULEE);
            assertThat(tache.equipeAssignee()).contains(equipe);
            assertThat(tache.motifDeCloture()).contains("Appareil rendu");
            assertThat(tache.assigneA()).isEmpty();
        }
    }

    @Nested
    @DisplayName("États et origines")
    class EnumerationsLisibles {

        @Test
        @DisplayName("distinguent les états terminaux des états ouverts")
        void etatsTerminaux() {
            assertThat(EtatTache.A_FAIRE.estTerminale()).isFalse();
            assertThat(EtatTache.EN_COURS.estTerminale()).isFalse();
            assertThat(EtatTache.FAITE.estTerminale()).isTrue();
            assertThat(EtatTache.ANNULEE.estTerminale()).isTrue();
        }

        @Test
        @DisplayName("portent toutes un libellé lisible : aucun écran n'a à les traduire")
        void libelles() {
            for (EtatTache etat : EtatTache.values()) {
                assertThat(etat.libelle()).isNotBlank();
            }
            for (OrigineTache origine : OrigineTache.values()) {
                assertThat(origine.libelle()).isNotBlank();
            }
        }
    }

    @Nested
    @DisplayName("cycle de vie configuré (DYN-08)")
    class CycleConfigure {

        /** Cycle d'un établissement : une validation médicale entre « en cours » et « faite ». */
        private final DefinitionDeCycleDeVie avecValidation = DefinitionDeCycleDeVie.publier(
                CycleDeVieDesTaches.DECLARATION,
                new DefinitionDeCycleDeVie.Contenu("NOUVELLE",
                        List.of(new EtatDuCycle("NOUVELLE", "Nouvelle", "A_FAIRE"),
                                new EtatDuCycle("A_VALIDER", "À valider par le médecin", "EN_COURS"),
                                new EtatDuCycle("VALIDEE", "Validée", "FAITE")),
                        List.of(new TransitionDuCycle("SOUMETTRE", "Soumettre", "NOUVELLE", "A_VALIDER", "p.q.r", true),
                                new TransitionDuCycle("VALIDER", "Valider", "A_VALIDER", "VALIDEE", "p.q.r", false))),
                new DefinitionDeCycleDeVie.Publication(3, "admin", MAINTENANT, permission -> true));

        private Tache ouvrirSous(DefinitionDeCycleDeVie cycle) {
            return Tache.ouvrir(new Tache.Ouverture(USAGER, SQ_CN, "Ajuster la médication", DEMAIN,
                    "inf.tremblay", null, OrigineTache.MANUELLE, null, "inf.tremblay"), cycle, MAINTENANT);
        }

        @Test
        @DisplayName("s'ouvre dans l'état initial configuré, et en lit la nature")
        void ouverture() {
            Tache tache = ouvrirSous(avecValidation);
            assertThat(tache.position()).isEqualTo(new PositionDansLeCycle("NOUVELLE", 3));
            assertThat(tache.etat()).isEqualTo(EtatTache.A_FAIRE);
        }

        @Test
        @DisplayName("une transition à motif l'exige; l'état intermédiaire garde sa nature; la fin clôt")
        void parcours() {
            Tache tache = ouvrirSous(avecValidation);
            assertThatThrownBy(() -> tache.transiter(avecValidation, new Tache.Passage("SOUMETTRE", " ", "inf.tremblay", MAINTENANT)))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("« Soumettre » exige un motif");

            tache.transiter(avecValidation, new Tache.Passage("SOUMETTRE", "Dose à revoir", "inf.tremblay", MAINTENANT));
            assertThat(tache.etat()).isEqualTo(EtatTache.EN_COURS);
            assertThat(tache.motifDeCloture()).as("un motif d'étape n'est pas un motif de clôture").isEmpty();

            tache.transiter(avecValidation, new Tache.Passage("VALIDER", null, "dr.gagnon", DEMAIN, fait(DEMAIN)));
            assertThat(tache.position().etat()).isEqualTo("VALIDEE");
            assertThat(tache.etat()).isEqualTo(EtatTache.FAITE);
            assertThat(tache.cloturePar()).contains("dr.gagnon");
            assertThat(tache.clotureeA()).contains(DEMAIN);
        }

        @Test
        @DisplayName("une annulation exige un motif même si la configuration l'a oublié")
        void annulationToujoursMotivee() {
            DefinitionDeCycleDeVie sansMotif = DefinitionDeCycleDeVie.publier(CycleDeVieDesTaches.DECLARATION,
                    new DefinitionDeCycleDeVie.Contenu("A_FAIRE",
                            List.of(new EtatDuCycle("A_FAIRE", "À faire", "A_FAIRE"),
                                    new EtatDuCycle("ANNULEE", "Annulée", "ANNULEE")),
                            List.of(new TransitionDuCycle("ANNULER", "Annuler", "A_FAIRE", "ANNULEE", "p.q.r", false))),
                    new DefinitionDeCycleDeVie.Publication(4, "admin", MAINTENANT, permission -> true));
            Tache tache = ouvrirSous(sansMotif);

            assertThatThrownBy(() -> tache.transiter(sansMotif, new Tache.Passage("ANNULER", null, "inf.tremblay", MAINTENANT)))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("écarté ou oublié");
            tache.transiter(sansMotif, new Tache.Passage("ANNULER", " Doublon ", "inf.tremblay", MAINTENANT));
            assertThat(tache.motifDeCloture()).contains("Doublon");
        }

        @Test
        @DisplayName("chaque pas ajoute exactement une ligne d'historique, motif d'étape compris")
        void historique() {
            Tache tache = ouvrirSous(avecValidation);
            assertThat(tache.transitionsEmpruntees()).singleElement().satisfies(origine -> {
                assertThat(origine.estOrigine()).isTrue();
                assertThat(origine.vers()).isEqualTo("NOUVELLE");
                assertThat(origine.versionDuCycle()).isEqualTo(3);
                assertThat(origine.auteur()).isEqualTo("inf.tremblay");
                assertThat(origine.survenueA()).isEqualTo(MAINTENANT);
            });

            tache.transiter(avecValidation, new Tache.Passage("SOUMETTRE", "  Dose à revoir ", "inf.tremblay", MAINTENANT));
            assertThatThrownBy(() -> tache.transiter(avecValidation, new Tache.Passage("SOUMETTRE", "x", "inf.tremblay", DEMAIN)))
                    .as("un pas refusé n'écrit rien").isInstanceOf(CycleDeVieInvalide.class);
            tache.transiter(avecValidation, new Tache.Passage("VALIDER", null, "dr.gagnon", DEMAIN, fait(DEMAIN)));

            assertThat(tache.transitionsEmpruntees()).hasSize(3);
            assertThat(tache.transitionsEmpruntees().get(1)).satisfies(soumission -> {
                assertThat(soumission.de()).isEqualTo("NOUVELLE");
                assertThat(soumission.vers()).isEqualTo("A_VALIDER");
                assertThat(soumission.transition()).isEqualTo("SOUMETTRE");
                assertThat(soumission.versionDuCycle()).isEqualTo(3);
                assertThat(soumission.motif()).isEqualTo("Dose à revoir");
            });
            assertThat(tache.transitionsEmpruntees().get(2)).satisfies(validation -> {
                assertThat(validation.auteur()).isEqualTo("dr.gagnon");
                assertThat(validation.survenueA()).isEqualTo(DEMAIN);
                assertThat(validation.motif()).isNull();
            });
            assertThat(new HistoriqueDeTache(tache.transitionsEmpruntees()).estComplet(tache.position())).isTrue();
        }

        @Test
        @DisplayName("une tâche relue ne porte que les pas faits depuis : l'historique antérieur reste en base")
        void relueSansHistorique() {
            Tache ouverte = ouvrirSous(avecValidation);
            Tache relue = Tache.reconstituer(ouverte.identifiant(), USAGER, SQ_CN, OrigineTache.MANUELLE, null,
                    "inf.tremblay", MAINTENANT, new Tache.EtatPersisteTache(EtatTache.A_FAIRE, ouverte.position(),
                            "Ajuster", DEMAIN, "inf.tremblay", null, Tache.Cloture.AUCUNE));
            assertThat(relue.transitionsEmpruntees()).isEmpty();

            relue.transiter(avecValidation, new Tache.Passage("SOUMETTRE", "Dose", "inf.tremblay", DEMAIN));
            assertThat(relue.transitionsEmpruntees()).extracting(TransitionDeTache::transition)
                    .containsExactly("SOUMETTRE");
            assertThatThrownBy(() -> relue.transitionsEmpruntees().clear())
                    .isInstanceOf(UnsupportedOperationException.class);
        }

        @Test
        @DisplayName("ne change jamais de règles : une autre version que la sienne est refusée")
        void versionRetenue() {
            Tache tache = ouvrirSous(avecValidation);
            assertThatThrownBy(() -> tache.transiter(CYCLE, new Tache.Passage("DEMARRER", null, "inf.tremblay", MAINTENANT)))
                    .isInstanceOf(CycleDeVieInvalide.class).hasMessageContaining("version 3");
        }
    }

    @Nested
    @DisplayName("Réassignation tracée (Devis 2.7, 5.5)")
    class Reassignation {

        private Tache.Reassignation vers(String intervenant, String motif) {
            return new Tache.Reassignation(intervenant, motif, "chef.equipe", DEMAIN);
        }

        @Test
        @DisplayName("consigne une ligne : porteur d'avant et d'après, auteur, instant, motif, sans changer l'état")
        void ligneConsignee() {
            IdentifiantEquipe equipe = new IdentifiantEquipe(UUID.randomUUID());
            Tache tache = ouvrir("inf.gagnon", equipe);
            tache.transiter(CYCLE, new Tache.Passage("DEMARRER", null, "inf.gagnon", MAINTENANT));

            tache.reassigner(vers("inf.lavoie", "  Absence de l'infirmière  "), true);

            assertThat(tache.assigneA()).contains("inf.lavoie");
            assertThat(tache.equipeAssignee()).as("l'équipe ne change pas").contains(equipe);
            assertThat(tache.etat()).isEqualTo(EtatTache.EN_COURS);
            TransitionDeTache ligne = tache.transitionsEmpruntees().getLast();
            assertThat(ligne.estReassignation()).isTrue();
            assertThat(ligne.de()).isEqualTo("EN_COURS");
            assertThat(ligne.vers()).isEqualTo("EN_COURS");
            assertThat(ligne.transition()).isNull();
            assertThat(ligne.versionDuCycle()).isEqualTo(1);
            assertThat(ligne.auteur()).isEqualTo("chef.equipe");
            assertThat(ligne.survenueA()).isEqualTo(DEMAIN);
            assertThat(ligne.motif()).isEqualTo("Absence de l'infirmière");
            assertThat(ligne.reassignation())
                    .isEqualTo(new TransitionDeTache.ChangementDePorteur("inf.gagnon", "inf.lavoie"));
            assertThat(new HistoriqueDeTache(tache.transitionsEmpruntees()).estComplet(tache.position())).isTrue();
        }

        @Test
        @DisplayName("refuse sans motif quand la règle l'exige, et ne change alors rien")
        void motifExige() {
            Tache tache = ouvrir("inf.gagnon", null);
            for (String motif : new String[] {null, "   "}) {
                assertThatThrownBy(() -> tache.reassigner(vers("inf.lavoie", motif), true))
                        .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("exige un motif");
            }
            assertThat(tache.assigneA()).contains("inf.gagnon");
            assertThat(tache.transitionsEmpruntees()).hasSize(1);
        }

        @Test
        @DisplayName("accepte sans motif quand la règle ne l'exige pas; la ligne est écrite quand même")
        void motifFacultatif() {
            Tache tache = ouvrir("inf.gagnon", null);

            tache.reassigner(vers("inf.lavoie", null), false);

            assertThat(tache.transitionsEmpruntees().getLast().motif()).isNull();
            assertThat(tache.transitionsEmpruntees().getLast().estReassignation()).isTrue();
        }

        @Test
        @DisplayName("rend la tâche à son équipe, jamais à personne")
        void renduALEquipe() {
            IdentifiantEquipe equipe = new IdentifiantEquipe(UUID.randomUUID());
            Tache avecEquipe = ouvrir("inf.gagnon", equipe);
            avecEquipe.reassigner(vers(" ", "Retour à l'équipe"), true);
            assertThat(avecEquipe.assigneA()).isEmpty();
            assertThat(avecEquipe.transitionsEmpruntees().getLast().reassignation().intervenantApres()).isNull();

            Tache sansEquipe = ouvrir("inf.gagnon", null);
            assertThatThrownBy(() -> sansEquipe.reassigner(vers(null, "Retour"), true))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("à défaut, par une équipe");
            assertThat(sansEquipe.transitionsEmpruntees()).as("un refus n'écrit rien").hasSize(1);
        }

        @Test
        @DisplayName("refuse de réassigner au même porteur, ou une tâche close")
        void refus() {
            Tache tache = ouvrir("inf.gagnon", null);
            assertThatThrownBy(() -> tache.reassigner(vers("inf.gagnon", "Rien"), true))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("déjà confiée");
            assertThatThrownBy(() -> tache.reassigner(vers("inf.lavoie", "m".repeat(513)), true))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("512");
            assertThat(tache.assigneA()).contains("inf.gagnon");

            tache.transiter(CYCLE, new Tache.Passage("TERMINER", null, "inf.gagnon", MAINTENANT, fait(MAINTENANT)));
            assertThatThrownBy(() -> tache.reassigner(vers("inf.lavoie", "Trop tard"), true))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("close");
            assertThat(tache.transitionsEmpruntees()).hasSize(2);
        }
    }
}
