package ca.vinaitsolution.telesoin.application.chronologie;

import static ca.vinaitsolution.telesoin.application.doubles.ConsignationDEssai.GRILLE;
import static ca.vinaitsolution.telesoin.application.doubles.ConsignationDEssai.ICI;
import static ca.vinaitsolution.telesoin.application.doubles.ConsignationDEssai.MAINTENANT;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.application.chronologie.ConsulterLeDossierChronologique.Criteres;
import ca.vinaitsolution.telesoin.application.chronologie.ConsulterLeDossierChronologique.Resultat;
import ca.vinaitsolution.telesoin.application.chronologie.ConsulterLeDossierChronologique.VueElement;
import ca.vinaitsolution.telesoin.application.chronologie.ConsulterLeDossierChronologique.VueModification;
import ca.vinaitsolution.telesoin.application.chronologie.ConsulterLeDossierChronologique.VueRubrique;
import ca.vinaitsolution.telesoin.application.doubles.DossierChronologiqueDEssai;
import ca.vinaitsolution.telesoin.application.intervention.DocumenterUneIntervention;
import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.application.questionnaire.RemplirUnFormulaire;
import ca.vinaitsolution.telesoin.domain.consentement.DeclarationDeConsentement;
import ca.vinaitsolution.telesoin.domain.intervention.NoteIntervention;
import ca.vinaitsolution.telesoin.domain.partage.ModeCollecte;
import ca.vinaitsolution.telesoin.domain.questionnaire.CorrectionDeFiche;
import ca.vinaitsolution.telesoin.domain.questionnaire.Destination;
import ca.vinaitsolution.telesoin.domain.questionnaire.Question;
import ca.vinaitsolution.telesoin.domain.questionnaire.ReponseQuestionnaire;
import ca.vinaitsolution.telesoin.domain.questionnaire.VersionQuestionnaire;
import java.time.Instant;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.Pagination;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.plateforme.CleDeModule;
import java.time.Duration;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/**
 * Critères 3.4 et 3.6 du Devis (ADR-0042) — la chronologie et l'historique réunissent les rubriques du
 * dossier sous les droits de chacune, sans rien recopier.
 */
@DisplayName("Chronologie et historique du dossier (critères 3.4 et 3.6)")
class ConsulterLeDossierChronologiqueTest {

    private static final Pagination TOUT = new Pagination(0, 200);

    private final DossierChronologiqueDEssai essai = new DossierChronologiqueDEssai();

    private Resultat<VueElement> chronologie(ContexteAutorisation qui) {
        return essai.dossier.chronologie(qui, essai.rita, Criteres.AUCUN, TOUT);
    }

    private Resultat<VueElement> chronologie(ContexteAutorisation qui, Criteres criteres) {
        return essai.dossier.chronologie(qui, essai.rita, criteres, TOUT);
    }

    private Resultat<VueModification> historique(ContexteAutorisation qui, Criteres criteres) {
        return essai.dossier.historique(qui, essai.rita, criteres, TOUT);
    }

    private static List<String> rubriques(Resultat<VueElement> resultat) {
        return resultat.page().elements().stream().map(VueElement::rubrique).toList();
    }

    private static ContexteAutorisation avec(String qui, String... permissions) {
        return new ContexteAutorisation(qui, ICI, Set.of(), Set.of(), Set.of(permissions));
    }

    private String note(java.time.Instant realiseeA) {
        return essai.banc.consigner(essai.infirmiere, "APPEL_TELEPHONIQUE", realiseeA);
    }

    private UUID fiche() {
        return essai.banc.remplir.remplir(essai.infirmiere, new RemplirUnFormulaire.Commande(essai.rita, GRILLE,
                Map.of("CHUTE", "NON")));
    }

    @Nested
    @DisplayName("Chronologie")
    class Chronologie {

        @Test
        @DisplayName("réunit les rubriques par date d'effet, et offre en filtre celles des modules actifs")
        void reunit() {
            note(MAINTENANT.minus(Duration.ofHours(3)));
            fiche();
            essai.plan(LocalDate.of(2026, 11, 1), null);
            essai.demande(DossierChronologiqueDEssai.NORD, "Soins de plaie");
            essai.consentement(DeclarationDeConsentement.Nature.ACCORD, 1, MAINTENANT.minus(Duration.ofDays(20)));
            essai.probleme("Plaie de pression au talon", MAINTENANT.minus(Duration.ofDays(15)));
            essai.visite(LocalDate.of(2026, 11, 25), null);

            Resultat<VueElement> lue = chronologie(essai.pilote);

            assertThat(rubriques(lue)).containsExactly("INTERVENTION_PLANIFIEE", "NOTE_D_INTERVENTION",
                    "DEMANDE_DE_SERVICES", "PROBLEME_DE_SANTE", "PLAN_D_INTERVENTION", "CONSENTEMENT");
            assertThat(lue.rubriques()).extracting(VueRubrique::code).startsWith("NOTE_D_INTERVENTION",
                    "FICHE_DE_FORMULAIRE", "PLAN_D_INTERVENTION", "DEMANDE_DE_SERVICES", "INTERVENTION_PLANIFIEE",
                    "CONSENTEMENT", "PROBLEME_DE_SANTE");
            VueElement demande = lue.page().elements().get(2);
            assertThat(demande.titre()).isEqualTo("Soins de plaie");
            assertThat(demande.detail()).contains("Service : Soins infirmiers", "Priorité : Régulière");
            assertThat(demande.equipe()).isEqualTo(DossierChronologiqueDEssai.NORD.valeur().toString());
            assertThat(demande.auteur()).isEqualTo("agent.inscription");
            assertThat(demande.complements()).extracting(ConsulterLeDossierChronologique.VueComplement::nature)
                    .contains("Réception");
            VueElement consentement = lue.page().elements().getLast();
            assertThat(consentement.titre()).isEqualTo("Accord — Communications");
            assertThat(consentement.detail()).contains("Verbalement, en personne", "Texte : 2026-01");
        }

        @Test
        @DisplayName("offre en filtre les services que portent les éléments lus, et retient ceux du service choisi")
        void parService() {
            note(MAINTENANT.minus(Duration.ofHours(3)));
            essai.demande(DossierChronologiqueDEssai.NORD, "Soins de plaie");
            essai.visite(LocalDate.of(2026, 11, 25), null);

            Resultat<VueElement> lue = chronologie(essai.pilote);
            assertThat(lue.services()).extracting(ConsulterLeDossierChronologique.VueValeur::libelle)
                    .containsExactly("Soins infirmiers");
            assertThat(lue.actes()).as("aucun service rendu au dossier : aucun acte").isEmpty();
            String soins = lue.services().getFirst().identifiant();
            VueElement demande = lue.page().elements().stream()
                    .filter(element -> element.rubrique().equals("DEMANDE_DE_SERVICES")).findFirst().orElseThrow();
            assertThat(demande.service().libelle()).isEqualTo("Soins infirmiers");
            assertThat(demande.actes()).isEmpty();
            assertThat(lue.page().elements().stream().filter(element -> element.rubrique()
                    .equals("NOTE_D_INTERVENTION")).findFirst().orElseThrow().service()).isNull();

            Criteres duService = new Criteres(Set.of(), null, null, null, null, null, soins, null);
            assertThat(rubriques(chronologie(essai.pilote, duService)))
                    .containsExactly("INTERVENTION_PLANIFIEE", "DEMANDE_DE_SERVICES");
            Criteres dUnActe = new Criteres(Set.of(), null, null, null, null, null, null, "acte-absent");
            assertThat(rubriques(chronologie(essai.pilote, dUnActe))).isEmpty();
            assertThat(historique(essai.pilote, duService).page().total())
                    .as("l'historique ignore le service : ses modifications n'en portent pas").isPositive();
            assertThat(historique(essai.pilote, duService).services()).isEmpty();
        }

        @Test
        @DisplayName("une note consignée au titre d'un service porte ce service, et le filtre « service » la retient")
        void noteAuService() {
            String auService = essai.banc.consignerAuService(essai.infirmiere, "APPEL_TELEPHONIQUE",
                    "SOINS_INFIRMIERS", MAINTENANT.minus(Duration.ofHours(2)));
            String sansService = note(MAINTENANT.minus(Duration.ofHours(1)));

            Resultat<VueElement> lue = chronologie(essai.infirmiere);
            VueElement rattachee = lue.page().elements().stream()
                    .filter(element -> element.identifiant().equals(auService)).findFirst().orElseThrow();
            assertThat(rattachee.service().libelle()).isEqualTo("Soins infirmiers");
            assertThat(lue.services()).extracting(ConsulterLeDossierChronologique.VueValeur::libelle)
                    .containsExactly("Soins infirmiers");

            Criteres duService = new Criteres(Set.of(), null, null, null, null, null,
                    rattachee.service().identifiant(), null);
            assertThat(chronologie(essai.infirmiere, duService).page().elements())
                    .extracting(VueElement::identifiant).contains(auService).doesNotContain(sansService);
        }

        @Test
        @DisplayName("une note tardive, rectifiée et complétée garde ses liens et ses signalements")
        void notes() {
            String note = note(MAINTENANT.minus(Duration.ofDays(2)));
            String rectification = essai.banc.documenter.rectifier(essai.infirmiere, note,
                    new DocumenterUneIntervention.Rectification("Saturation à 91 %", "Erreur de transcription"));
            essai.banc.documenter.completer(essai.infirmiere, note, "Résultat de laboratoire reçu.");

            List<VueElement> lues = chronologie(essai.infirmiere).page().elements();

            VueElement originale = lues.stream().filter(element -> element.identifiant().equals(note)).findFirst()
                    .orElseThrow();
            assertThat(originale.signalements()).containsExactly("Note tardive", "Rectifiée depuis");
            assertThat(originale.complements()).singleElement().satisfies(complement -> {
                assertThat(complement.nature()).isEqualTo("Addenda");
                assertThat(complement.texte()).isEqualTo("Résultat de laboratoire reçu.");
            });
            assertThat(originale.effetA()).isEqualTo(MAINTENANT.minus(Duration.ofDays(2)));
            assertThat(originale.consigneA()).isEqualTo(MAINTENANT);
            VueElement rectificative = lues.stream().filter(element -> element.identifiant().equals(rectification))
                    .findFirst().orElseThrow();
            assertThat(rectificative.signalements()).containsExactly("Rectification");
            assertThat(rectificative.lieA()).isEqualTo(note);
            assertThat(rectificative.complements()).extracting(ConsulterLeDossierChronologique.VueComplement::texte)
                    .containsExactly("Erreur de transcription");
        }

        @Test
        @DisplayName("une fiche corrigée reste lisible; sa correction la désigne avec son motif")
        void fiches() {
            UUID originale = fiche();
            UUID corrective = essai.banc.remplir.corriger(essai.infirmiere, new RemplirUnFormulaire.Correction(
                    essai.rita, originale, Map.of("CHUTE", "OUI"), "Chute rapportée par la fille"));

            List<VueElement> lues = chronologie(essai.infirmiere).page().elements();

            assertThat(lues).filteredOn(element -> element.identifiant().equals(originale.toString())).singleElement()
                    .satisfies(element -> {
                        assertThat(element.signalements()).containsExactly("Corrigée depuis");
                        assertThat(element.titre()).isEqualTo("Grille de risque de chute");
                        assertThat(element.detail()).isEqualTo("Chute depuis la dernière visite? : NON");
                    });
            assertThat(lues).filteredOn(element -> element.identifiant().equals(corrective.toString())).singleElement()
                    .satisfies(element -> {
                        assertThat(element.signalements()).containsExactly("Correction");
                        assertThat(element.lieA()).isEqualTo(originale.toString());
                        assertThat(element.complements().getFirst().texte()).isEqualTo("Chute rapportée par la fille");
                    });
        }

        @Test
        @DisplayName("les réponses de l'usager restent au télésuivi; une correction sans motif le dit sans l'inventer")
        void reponsesDeLUsagerEtCorrectionSansMotif() {
            essai.banc.formulaires.versions.add(new VersionQuestionnaire("AUTO", 1, "Auto-évaluation",
                    List.of(Question.ouiNon("Q", "Essoufflé?", true)), List.of(), Instant.EPOCH, Destination.USAGER));
            UUID reponse = UUID.randomUUID();
            essai.banc.formulaires.enregistrerReponse(new ReponseQuestionnaire(reponse, essai.rita, ICI, "AUTO", 1,
                    MAINTENANT, "rita", ModeCollecte.SAISIE_USAGER, Map.of("Q", "OUI")));
            UUID originale = fiche();
            UUID corrective = fiche();
            essai.banc.corrections.consigner(new CorrectionDeFiche(UUID.randomUUID(), ICI, essai.rita, originale,
                    corrective, null, "inf.essai", MAINTENANT));
            essai.banc.corrections.consigner(new CorrectionDeFiche(UUID.randomUUID(), ICI, essai.rita, originale,
                    reponse, null, "rita", MAINTENANT));

            List<VueElement> lues = chronologie(essai.infirmiere).page().elements();

            assertThat(lues).extracting(VueElement::identifiant).doesNotContain(reponse.toString())
                    .contains(originale.toString(), corrective.toString());
            assertThat(lues).filteredOn(element -> element.identifiant().equals(corrective.toString())).singleElement()
                    .satisfies(element -> assertThat(element.complements().getFirst().texte())
                            .isEqualTo("aucun motif consigné"));
            assertThat(historique(essai.infirmiere, Criteres.AUCUN).page().elements()).singleElement()
                    .satisfies(ligne -> assertThat(ligne.changements()).contains("Motif : aucun motif consigné"));
        }

        @Test
        @DisplayName("une rubrique que la personne ne peut pas lire n'apparaît pas, sans refuser le reste")
        void permissionDeChaqueSource() {
            note(null);
            fiche();
            essai.probleme("Diabète de type 2", MAINTENANT.minus(Duration.ofDays(3)));

            ContexteAutorisation sansFormulaires = avec("inf.essai", "usager.chronologie.consulter",
                    "dossier-sante.dossier.consulter");
            ContexteAutorisation chronologieSeule = avec("inf.essai", "usager.chronologie.consulter");

            assertThat(rubriques(chronologie(sansFormulaires)))
                    .containsExactlyInAnyOrder("NOTE_D_INTERVENTION", "PROBLEME_DE_SANTE");
            assertThat(chronologie(chronologieSeule).page().elements()).isEmpty();
        }

        @Test
        @DisplayName("un module inactif n'est pas lu, et sa rubrique n'est pas offerte")
        void moduleInactif() {
            essai.demande(DossierChronologiqueDEssai.NORD, "Aide au bain");
            essai.modulesInactifs.add(new CleDeModule("demandes"));

            Resultat<VueElement> lue = chronologie(essai.pilote);

            assertThat(rubriques(lue)).doesNotContain("DEMANDE_DE_SERVICES");
            assertThat(lue.rubriques()).extracting(VueRubrique::code).doesNotContain("DEMANDE_DE_SERVICES");
        }

        @Test
        @DisplayName("à portée d'équipe, seules les demandes de ses équipes")
        void porteeDEquipe() {
            essai.demande(DossierChronologiqueDEssai.NORD, "Soins de plaie");
            essai.demande(DossierChronologiqueDEssai.SUD, "Aide au bain");
            ContexteAutorisation limitee = new ContexteAutorisation("inf.essai", ICI, Set.of(), Set.of(),
                    Set.of("usager.chronologie.consulter", "demandes.demandes.consulter"))
                    .avecPortee(Set.of("demandes.demandes.consulter"));

            assertThat(chronologie(limitee).page().elements()).extracting(VueElement::titre)
                    .containsExactly("Soins de plaie");
        }

        @Test
        @DisplayName("interventions planifiées : la vue d'équipe voit tout, l'agenda seulement où l'on est assigné")
        void interventions() {
            essai.visite(LocalDate.of(2026, 11, 16), "Usagère hospitalisée");
            essai.visite(LocalDate.of(2026, 11, 26), null);

            List<VueElement> vues = chronologie(essai.pilote).page().elements();

            assertThat(vues).extracting(VueElement::titre).containsExactly("Soins infirmiers — Prévue",
                    "Soins infirmiers — Annulée");
            VueElement annulee = vues.getLast();
            assertThat(annulee.signalements()).containsExactly("Annulée");
            assertThat(annulee.complements().getFirst().texte()).isEqualTo("Usagère hospitalisée");
            assertThat(annulee.detail()).contains("Visite à domicile", "Lieu : Domicile", "aucun intervenant assigné");
            assertThat(chronologie(essai.infirmiere).page().elements()).isEmpty();
            ContexteAutorisation piloteDuSud = new ContexteAutorisation("inf.sud", ICI, Set.of(), Set.of(),
                    Set.of("usager.chronologie.consulter", "planification.equipe.consulter"))
                    .avecPortee(Set.of("planification.equipe.consulter"));
            assertThat(chronologie(piloteDuSud).page().elements()).isEmpty();
            ContexteAutorisation piloteDuNord = new ContexteAutorisation("pilote.essai", ICI, Set.of(), Set.of(),
                    Set.of("usager.chronologie.consulter", "planification.equipe.consulter"))
                    .avecPortee(Set.of("planification.equipe.consulter"));
            assertThat(chronologie(piloteDuNord).page().elements()).hasSize(2);
        }

        @Test
        @DisplayName("filtres : période au calendrier de l'établissement, rubrique, équipe; rubrique inconnue refusée")
        void filtres() {
            note(LocalDate.of(2026, 11, 3).atStartOfDay(DossierChronologiqueDEssai.TORONTO).toInstant());
            note(LocalDate.of(2026, 11, 6).atStartOfDay(DossierChronologiqueDEssai.TORONTO).toInstant()
                    .minusSeconds(1));
            note(LocalDate.of(2026, 11, 6).atStartOfDay(DossierChronologiqueDEssai.TORONTO).toInstant());
            essai.demande(DossierChronologiqueDEssai.NORD, "Soins de plaie");

            Criteres periode = new Criteres(Set.of(), LocalDate.of(2026, 11, 3), LocalDate.of(2026, 11, 5), null, null,
                    null);
            assertThat(chronologie(essai.pilote, periode).page().total()).isEqualTo(2);
            Criteres equipe = new Criteres(Set.of(), null, null, null, DossierChronologiqueDEssai.NORD.valeur(), null);
            assertThat(rubriques(chronologie(essai.pilote, equipe))).containsExactly("DEMANDE_DE_SERVICES");
            Criteres notes = new Criteres(Set.of("NOTE_D_INTERVENTION"), null, null, "inf.essai", null, "appel");
            assertThat(chronologie(essai.pilote, notes).page().total()).isEqualTo(3);
            assertThatThrownBy(() -> chronologie(essai.pilote, new Criteres(Set.of("INCONNUE"), null, null, null, null,
                    null))).isInstanceOf(RegleMetierViolee.class).hasMessageContaining("INCONNUE");
            assertThatThrownBy(() -> chronologie(essai.pilote, new Criteres(null, LocalDate.of(2026, 11, 5),
                    LocalDate.of(2026, 11, 3), null, null, null))).isInstanceOf(RegleMetierViolee.class);
        }

        @Test
        @DisplayName("refus : sans permission de la chronologie; usager d'un autre établissement")
        void refus() {
            assertThatThrownBy(() -> chronologie(avec("inf.essai", "dossier-sante.dossier.consulter")))
                    .isInstanceOf(AccesRefuse.class);
            assertThatThrownBy(() -> chronologie(new ContexteAutorisation("parc", ICI, Set.of(),
                    Set.of(Role.ROLE_TS_PARC)))).isInstanceOf(AccesRefuse.class);
            ContexteAutorisation ailleurs = new ContexteAutorisation("pilote.essai",
                    IdentifiantEtablissement.abitibiTemiscamingue(), Set.of(), Set.of(Role.ROLE_TS_PILOTAGE));
            assertThatThrownBy(() -> essai.dossier.chronologie(ailleurs, essai.rita, Criteres.AUCUN, TOUT))
                    .isInstanceOf(RessourceIntrouvable.class);
            assertThatThrownBy(() -> essai.dossier.historique(essai.pilote, new IdentifiantUsager(UUID.randomUUID()),
                    Criteres.AUCUN, TOUT)).isInstanceOf(RessourceIntrouvable.class);
        }
    }

    @Nested
    @DisplayName("Historique")
    class Historique {

        @Test
        @DisplayName("chaque modification avec son auteur et son instant, la plus récente d'abord")
        void reunit() {
            essai.ficheModifiee(MAINTENANT.minus(Duration.ofDays(9)));
            String note = note(MAINTENANT.minus(Duration.ofHours(2)));
            essai.banc.documenter.rectifier(essai.infirmiere, note,
                    new DocumenterUneIntervention.Rectification("Texte corrigé", "Erreur de saisie"));
            essai.banc.documenter.completer(essai.infirmiere, note, "Précision ajoutée.");
            // Une rectification consignée avant que le motif ne soit exigé n'en a pas : l'historique le dit.
            NoteIntervention originale = essai.banc.interventions.contenu.getFirst();
            essai.banc.interventions.consigner(new NoteIntervention(UUID.randomUUID(), essai.rita, ICI,
                    originale.type(), "Ancienne rectification", Duration.ofMinutes(5), null, originale.identifiant(),
                    null, "inf.essai", originale.realiseeA(), MAINTENANT.minus(Duration.ofHours(1))));
            UUID fiche = fiche();
            essai.banc.remplir.corriger(essai.infirmiere, new RemplirUnFormulaire.Correction(essai.rita, fiche,
                    Map.of("CHUTE", "OUI"), "Erreur"));
            essai.plan(LocalDate.of(2026, 11, 1), "Chute récente");
            essai.consentement(DeclarationDeConsentement.Nature.ACCORD, 1, MAINTENANT.minus(Duration.ofDays(20)));
            essai.consentement(DeclarationDeConsentement.Nature.REVOCATION, 2, MAINTENANT.minus(Duration.ofDays(1)));
            essai.traiter(essai.demande(DossierChronologiqueDEssai.NORD, "Soins de plaie"));
            essai.visite(LocalDate.of(2026, 11, 16), "Usagère hospitalisée");

            List<VueModification> lues = historique(essai.infirmiere, Criteres.AUCUN).page().elements();

            assertThat(lues).extracting(VueModification::rubrique).contains("FICHE_USAGER", "NOTE_D_INTERVENTION",
                    "FICHE_DE_FORMULAIRE", "PLAN_D_INTERVENTION", "CONSENTEMENT", "DEMANDE_DE_SERVICES");
            assertThat(lues).extracting(VueModification::consigneeA).isSortedAccordingTo(
                    java.util.Comparator.reverseOrder());
            assertThat(lues).filteredOn(ligne -> ligne.rubrique().equals("FICHE_USAGER")).singleElement()
                    .satisfies(ligne -> {
                        assertThat(ligne.auteur()).isEqualTo("agent.inscription");
                        assertThat(ligne.changements()).containsExactly("Téléphone : 418 555-0101 → 418 555-0199",
                                "Courriel : (vide) → rita@exemple.ca");
                    });
            assertThat(lues).filteredOn(ligne -> ligne.rubrique().equals("NOTE_D_INTERVENTION"))
                    .flatExtracting(VueModification::changements)
                    .contains("Note rectificative consignée", "Motif : Erreur de saisie", "Motif : aucun motif consigné",
                            "Addenda : Précision ajoutée.");
            assertThat(lues).filteredOn(ligne -> ligne.rubrique().equals("FICHE_DE_FORMULAIRE")).singleElement()
                    .satisfies(ligne -> assertThat(ligne.changements()).contains("Motif : Erreur"));
            assertThat(lues).filteredOn(ligne -> ligne.rubrique().equals("PLAN_D_INTERVENTION"))
                    .flatExtracting(VueModification::changements)
                    .contains("Ouverture du plan", "Révision — motif : Chute récente",
                            "Ajouté : Soutenir la proche aidante");
            assertThat(lues).filteredOn(ligne -> ligne.rubrique().equals("CONSENTEMENT"))
                    .extracting(ligne -> ligne.changements().getFirst()).containsExactly("Révocation consigné",
                            "Accord consigné");
            assertThat(lues).filteredOn(ligne -> ligne.rubrique().equals("DEMANDE_DE_SERVICES"))
                    .flatExtracting(VueModification::changements).anyMatch(texte -> texte.startsWith("Réception"))
                    .contains("Assignation : (aucun) → inf.essai", "Motif : Usagère hospitalisée")
                    .anyMatch(texte -> texte.startsWith("Changement d'état : ") && texte.endsWith("(Suspendre)"));
            // L'intervenante n'a que son agenda : les interventions non assignées ne sont pas les siennes.
            assertThat(lues).extracting(VueModification::rubrique).doesNotContain("INTERVENTION_PLANIFIEE");
            assertThat(historique(essai.pilote, Criteres.AUCUN).page().elements())
                    .filteredOn(ligne -> ligne.rubrique().equals("INTERVENTION_PLANIFIEE"))
                    .extracting(VueModification::objet).hasSize(2);
        }

        @Test
        @DisplayName("se filtre par rubrique, et ne refuse pas une rubrique illisible")
        void filtres() {
            essai.ficheModifiee(MAINTENANT.minus(Duration.ofDays(9)));
            essai.plan(LocalDate.of(2026, 11, 1), null);

            Resultat<VueModification> fiche = historique(essai.pilote, new Criteres(Set.of("FICHE_USAGER"), null,
                    null, null, null, null));
            assertThat(fiche.page().elements()).extracting(VueModification::rubrique).containsExactly("FICHE_USAGER");
            assertThat(fiche.rubriques()).extracting(VueRubrique::code).contains("FICHE_USAGER", "PLAN_D_INTERVENTION");
            assertThat(historique(avec("x", "usager.chronologie.consulter"), Criteres.AUCUN).page().elements())
                    .isEmpty();
        }
    }

    @Test
    @DisplayName("chaque lecture laisse sa propre trace au journal, l'usager nommé")
    void journalisee() throws NoSuchMethodException {
        assertThat(ConsulterLeDossierChronologique.class.getMethod("chronologie", ContexteAutorisation.class,
                IdentifiantUsager.class, Criteres.class, Pagination.class).getAnnotation(Journalise.class).value())
                .isEqualTo(ActeJournalise.CONSULTER_LA_CHRONOLOGIE_DU_DOSSIER);
        assertThat(ConsulterLeDossierChronologique.class.getMethod("historique", ContexteAutorisation.class,
                IdentifiantUsager.class, Criteres.class, Pagination.class).getAnnotation(Journalise.class).value())
                .isEqualTo(ActeJournalise.CONSULTER_L_HISTORIQUE_DU_DOSSIER);
    }
}
