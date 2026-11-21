package ca.vinaitsolution.telesoin.application.exercice;

import static ca.vinaitsolution.telesoin.application.doubles.ConsignationDEssai.GRILLE;
import static ca.vinaitsolution.telesoin.application.doubles.ConsignationDEssai.ICI;
import static ca.vinaitsolution.telesoin.application.doubles.ConsignationDEssai.MAINTENANT;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.application.doubles.ConsignationDEssai;
import ca.vinaitsolution.telesoin.application.doubles.ParametresDEssai;
import ca.vinaitsolution.telesoin.application.intervention.DocumenterUneIntervention;
import ca.vinaitsolution.telesoin.application.intervention.SeuilDeNoteTardive;
import ca.vinaitsolution.telesoin.application.questionnaire.RemplirUnFormulaire;
import ca.vinaitsolution.telesoin.domain.exercice.ChampDExerciceNonAutorise;
import ca.vinaitsolution.telesoin.domain.exercice.NatureDeConsignation;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.Pagination;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.questionnaire.Destination;
import ca.vinaitsolution.telesoin.domain.questionnaire.Question;
import ca.vinaitsolution.telesoin.domain.questionnaire.VersionQuestionnaire;
import java.time.Duration;
import java.time.Instant;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/** Devis 4.1, 4.6 et 4.7 (US-421, ADR-0039) : les cas d'utilisation, sur doubles en mémoire. */
@DisplayName("Consignation par champ d'exercice — cas d'utilisation")
class ConsignationParChampDExerciceApplicationTest {

    private final ConsignationDEssai banc = new ConsignationDEssai().avecLesChampsAttribues();

    @Nested
    @DisplayName("Administration des règles et des champs")
    class Administration {

        @Test
        @DisplayName("une règle se définit, se relit triée, et se redéfinit par une définition plus récente")
        void definirEtRelire() {
            banc.reserverLeFormulaire(GRILLE, "INFIRMIERE", false);
            banc.reserverLeType("ENSEIGNEMENT", "INFIRMIERE", true);
            banc.reserverLeType("ENSEIGNEMENT", null, false);

            List<AdministrerLaConsignation.VueRegle> regles = banc.administrer.regles(banc.administration);

            assertThat(regles).extracting(AdministrerLaConsignation.VueRegle::nature)
                    .containsExactly(NatureDeConsignation.TYPE_DE_NOTE, NatureDeConsignation.FICHE_DE_FORMULAIRE);
            assertThat(regles.get(0).champs()).isEmpty();
            assertThat(regles.get(0).motifDeCorrectionExige()).isFalse();
            assertThat(regles.get(0).definiePar()).isEqualTo("admin.essai");
            assertThat(regles.get(0).definieA()).isEqualTo(MAINTENANT);
            assertThat(regles.get(1).reference()).isEqualTo(GRILLE);
            assertThat(regles.get(1).champs()).singleElement().satisfies(champ -> {
                assertThat(champ.code()).isEqualTo("INFIRMIERE");
                assertThat(champ.libelle()).isEqualTo("Infirmière ou infirmier");
                assertThat(champ.actif()).isTrue();
            });
        }

        @Test
        @DisplayName("un code de formulaire se normalise; une référence invalide, un type ou un champ inconnus sont refusés")
        void validation() {
            AdministrerLaConsignation.VueRegle regle = banc.administrer.definir(banc.administration,
                    new AdministrerLaConsignation.Definition(NatureDeConsignation.FICHE_DE_FORMULAIRE, " grille-chute ",
                            null, true));
            assertThat(regle.reference()).isEqualTo(GRILLE);

            assertThatThrownBy(() -> definir(NatureDeConsignation.FICHE_DE_FORMULAIRE, "code invalide", Set.of()))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("code");
            assertThatThrownBy(() -> definir(NatureDeConsignation.TYPE_DE_NOTE, "pas-un-uuid", Set.of()))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("identifiant");
            // ADR-0056 : une référence absente de son catalogue est une règle mal formée (422), dite en clair.
            assertThatThrownBy(() -> definir(NatureDeConsignation.TYPE_DE_NOTE, UUID.randomUUID().toString(), Set.of()))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("« type-d-intervention »");
            assertThatThrownBy(() -> definir(NatureDeConsignation.FICHE_DE_FORMULAIRE, GRILLE, Set.of(UUID.randomUUID())))
                    .isInstanceOf(RessourceIntrouvable.class);
            assertThatThrownBy(() -> definir(NatureDeConsignation.FICHE_DE_FORMULAIRE, " ", Set.of()))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> definir(NatureDeConsignation.FICHE_DE_FORMULAIRE, null, Set.of()))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> definir(null, GRILLE, Set.of())).isInstanceOf(RegleMetierViolee.class);
        }

        private AdministrerLaConsignation.VueRegle definir(NatureDeConsignation nature, String reference,
                                                          Set<UUID> champs) {
            return banc.administrer.definir(banc.administration,
                    new AdministrerLaConsignation.Definition(nature, reference, champs, true));
        }

        @Test
        @DisplayName("attribuer et retirer : seuls les gestes effectifs s'inscrivent, le registre explique l'état")
        void attribuerEtRetirer() {
            UUID infirmiere = banc.profession("INFIRMIERE");
            banc.administrer.attribuer(banc.administration, "ts.essai", infirmiere);
            banc.administrer.attribuer(banc.administration, "ts.essai", infirmiere);
            banc.administrer.retirer(banc.administration, "ts.essai", banc.profession("TRAVAILLEUR_SOCIAL"));
            banc.administrer.retirer(banc.administration, "ts.essai", banc.profession("MEDECIN"));

            AdministrerLaConsignation.VueChampsDuCompte vue = banc.administrer.champsDe(banc.administration, "ts.essai");

            assertThat(vue.compte()).isEqualTo("ts.essai");
            assertThat(vue.champs()).extracting(AdministrerLaConsignation.VueChamp::code).containsExactly("INFIRMIERE");
            assertThat(vue.mouvements()).extracting(mouvement -> mouvement.champ().code() + ":" + mouvement.attribution())
                    .containsExactly("TRAVAILLEUR_SOCIAL:true", "INFIRMIERE:true", "TRAVAILLEUR_SOCIAL:false");
            assertThat(vue.mouvements()).allSatisfy(mouvement -> {
                assertThat(mouvement.par()).isEqualTo("admin.essai");
                assertThat(mouvement.le()).isEqualTo(MAINTENANT);
            });
        }

        @Test
        @DisplayName("un compte inconnu, d'un autre établissement ou vide, un champ inconnu ou absent sont refusés")
        void comptesEtChampsRefuses() {
            UUID infirmiere = banc.profession("INFIRMIERE");
            assertThatThrownBy(() -> banc.administrer.champsDe(banc.administration, "inconnu.essai"))
                    .isInstanceOf(RessourceIntrouvable.class);
            ContexteAutorisation ailleurs = new ContexteAutorisation("admin.ailleurs",
                    IdentifiantEtablissement.abitibiTemiscamingue(), Set.of(), EnumSet.of(Role.ROLE_TS_ADMINISTRATION));
            assertThatThrownBy(() -> banc.administrer.attribuer(ailleurs, "inf.essai", infirmiere))
                    .isInstanceOf(RessourceIntrouvable.class);
            assertThatThrownBy(() -> banc.administrer.attribuer(banc.administration, " ", infirmiere))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> banc.administrer.attribuer(banc.administration, null, infirmiere))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> banc.administrer.attribuer(banc.administration, "inf.essai", UUID.randomUUID()))
                    .isInstanceOf(RessourceIntrouvable.class);
            assertThatThrownBy(() -> banc.administrer.retirer(banc.administration, "inf.essai", UUID.randomUUID()))
                    .isInstanceOf(RessourceIntrouvable.class);
            assertThatThrownBy(() -> banc.administrer.retirer(banc.administration, "inf.essai", null))
                    .isInstanceOf(RegleMetierViolee.class);
        }

        @Test
        @DisplayName("hors de l'administration, rien ne se lit ni ne s'écrit")
        void reserveeALAdministration() {
            UUID infirmiere = banc.profession("INFIRMIERE");
            ContexteAutorisation intervenante = banc.infirmiere;
            assertThatThrownBy(() -> banc.administrer.regles(intervenante)).isInstanceOf(AccesRefuse.class);
            assertThatThrownBy(() -> banc.administrer.definir(intervenante, new AdministrerLaConsignation.Definition(
                    NatureDeConsignation.FICHE_DE_FORMULAIRE, GRILLE, Set.of(), true))).isInstanceOf(AccesRefuse.class);
            assertThatThrownBy(() -> banc.administrer.champsDe(intervenante, "inf.essai")).isInstanceOf(AccesRefuse.class);
            assertThatThrownBy(() -> banc.administrer.attribuer(intervenante, "inf.essai", infirmiere))
                    .isInstanceOf(AccesRefuse.class);
            assertThatThrownBy(() -> banc.administrer.retirer(intervenante, "inf.essai", infirmiere))
                    .isInstanceOf(AccesRefuse.class);
        }
    }

    @Nested
    @DisplayName("Notes d'intervention")
    class Notes {

        @Test
        @DisplayName("un type réservé se consigne par le champ autorisé, est refusé aux autres et absent de leurs types permis")
        void typeReserve() {
            banc.reserverLeType("ENSEIGNEMENT", "INFIRMIERE", true);

            assertThat(banc.consigner(banc.infirmiere, "ENSEIGNEMENT", null)).isNotBlank();
            assertThatThrownBy(() -> banc.consigner(banc.travailleuseSociale, "ENSEIGNEMENT", null))
                    .isInstanceOf(ChampDExerciceNonAutorise.class);
            assertThat(banc.interventions.contenu).hasSize(1);
            assertThat(banc.documenter.typesPermis(banc.travailleuseSociale))
                    .extracting(DocumenterUneIntervention.VueTypePermis::code).containsExactly("APPEL_TELEPHONIQUE");
            assertThat(banc.documenter.typesPermis(banc.infirmiere))
                    .extracting(DocumenterUneIntervention.VueTypePermis::code)
                    .containsExactly("APPEL_TELEPHONIQUE", "ENSEIGNEMENT");
            assertThat(banc.documenter.typesPermis(banc.infirmiere))
                    .allSatisfy(type -> assertThat(type.motifDeCorrectionExige()).isTrue());
            assertThatThrownBy(() -> banc.documenter.typesPermis(banc.administration)).isInstanceOf(AccesRefuse.class);
        }

        @Test
        @DisplayName("la rectification suit la règle du type : sans motif si facultatif, refusée sinon, refusée hors du champ")
        void rectification() {
            String appel = banc.consigner(banc.infirmiere, "APPEL_TELEPHONIQUE", null);
            assertThatThrownBy(() -> banc.documenter.rectifier(banc.infirmiere, appel,
                    new DocumenterUneIntervention.Rectification("Corrigé", " ")))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("motif est obligatoire");

            banc.reserverLeType("APPEL_TELEPHONIQUE", "INFIRMIERE", false);
            String rectification = banc.documenter.rectifier(banc.infirmiere, appel,
                    new DocumenterUneIntervention.Rectification("Corrigé", null));

            assertThat(banc.interventions.contenu).filteredOn(note -> note.identifiant().toString().equals(rectification))
                    .singleElement().satisfies(note -> assertThat(note.motifRectification()).isNull());
            assertThatThrownBy(() -> banc.documenter.rectifier(banc.travailleuseSociale, appel,
                    new DocumenterUneIntervention.Rectification("Corrigé encore", "Erreur")))
                    .isInstanceOf(ChampDExerciceNonAutorise.class);
        }

        @Test
        @DisplayName("un addenda se rattache à la note, qui reste non rectifiée, et se relit avec elle")
        void addenda() {
            String appel = banc.consigner(banc.infirmiere, "APPEL_TELEPHONIQUE", null);

            String addenda = banc.documenter.completer(banc.infirmiere, appel, "Résultat reçu : normal.");

            assertThat(banc.documenter.notesDe(banc.infirmiere, banc.rita.identifiant(), Pagination.premiere())
                    .elements()).singleElement().satisfies(note -> {
                        assertThat(note.noteRectifiee()).isNull();
                        assertThat(note.addenda()).singleElement().satisfies(vue -> {
                            assertThat(vue.identifiant()).isEqualTo(addenda);
                            assertThat(vue.texte()).isEqualTo("Résultat reçu : normal.");
                            assertThat(vue.auteur()).isEqualTo("inf.essai");
                            assertThat(vue.consigneA()).isEqualTo(MAINTENANT);
                        });
                    });
            assertThatThrownBy(() -> banc.documenter.completer(banc.infirmiere, UUID.randomUUID().toString(), "x"))
                    .isInstanceOf(RessourceIntrouvable.class);
            ContexteAutorisation usager = new ContexteAutorisation("usager", ICI, Set.of(), EnumSet.of(Role.ROLE_TS_USAGER));
            assertThatThrownBy(() -> banc.documenter.completer(usager, appel, "x")).isInstanceOf(AccesRefuse.class);
            banc.reserverLeType("APPEL_TELEPHONIQUE", "INFIRMIERE", true);
            assertThatThrownBy(() -> banc.documenter.completer(banc.travailleuseSociale, appel, "x"))
                    .isInstanceOf(ChampDExerciceNonAutorise.class);
        }

        @Test
        @DisplayName("une note consignée deux jours après l'intervention est signalée tardive, avec son délai")
        void noteTardive() {
            banc.consigner(banc.infirmiere, "APPEL_TELEPHONIQUE", MAINTENANT.minus(Duration.ofDays(2)));
            banc.consigner(banc.infirmiere, "APPEL_TELEPHONIQUE", MAINTENANT.minus(Duration.ofHours(2)));

            assertThat(banc.documenter.notesDe(banc.infirmiere, banc.rita.identifiant(), Pagination.premiere())
                    .elements()).extracting(DocumenterUneIntervention.VueNote::tardive,
                            DocumenterUneIntervention.VueNote::delaiDeConsignationMinutes)
                    .containsExactlyInAnyOrder(org.assertj.core.groups.Tuple.tuple(true, 2880L),
                            org.assertj.core.groups.Tuple.tuple(false, 120L));
        }

        @Test
        @DisplayName("le seuil se lit dans les paramètres de l'établissement, 24 heures par défaut")
        void seuilParametre() {
            ca.vinaitsolution.telesoin.domain.plateforme.CatalogueDesModules catalogue =
                    ca.vinaitsolution.telesoin.domain.plateforme.CatalogueDesModules.constituer(List.of(
                            ca.vinaitsolution.telesoin.domain.plateforme.DescripteurDeModule.declarer(
                                    SeuilDeNoteTardive.MODULE, "1", Set.of(), Set.of("intervention"), true)
                                    .avecParametres(ca.vinaitsolution.telesoin.domain.plateforme.ChampDeConfiguration
                                            .entier(SeuilDeNoteTardive.PARAMETRE, 60, 43_200,
                                                    SeuilDeNoteTardive.DEFAUT_MINUTES))));
            IdentifiantEtablissement abitibi = IdentifiantEtablissement.abitibiTemiscamingue();
            ParametresDEssai depot = new ParametresDEssai(ConsignationDEssai.HORLOGE)
                    .avec(abitibi, SeuilDeNoteTardive.MODULE, SeuilDeNoteTardive.PARAMETRE, "120");
            SeuilDeNoteTardive selon = SeuilDeNoteTardive.selon(
                    new ca.vinaitsolution.telesoin.application.plateforme.ParametresDEtablissement(catalogue, depot,
                            ConsignationDEssai.HORLOGE));

            assertThat(selon.seuil(ICI)).isEqualTo(Duration.ofHours(24));
            assertThat(selon.seuil(abitibi)).isEqualTo(Duration.ofHours(2));
            assertThat(SeuilDeNoteTardive.parDefaut().seuil(ICI)).isEqualTo(Duration.ofMinutes(1_440));
        }
    }

    @Nested
    @DisplayName("Fiches de formulaire")
    class Fiches {

        private UUID ficheRemplie() {
            return banc.remplir.remplir(banc.infirmiere, new RemplirUnFormulaire.Commande(banc.rita.identifiant(), GRILLE,
                    Map.of("CHUTE", "NON")));
        }

        private UUID corriger(ContexteAutorisation qui, UUID fiche, String motif) {
            return banc.remplir.corriger(qui, new RemplirUnFormulaire.Correction(banc.rita.identifiant(), fiche,
                    Map.of("CHUTE", "OUI"), motif));
        }

        @Test
        @DisplayName("une fiche se corrige par une nouvelle, liée et motivée; l'originale reste lisible, marquée corrigée")
        void corriger() {
            UUID originale = ficheRemplie();

            UUID corrective = corriger(banc.infirmiere, originale, "Chute rapportée par la fille");

            List<RemplirUnFormulaire.VueFiche> fiches = banc.remplir.fiches(banc.infirmiere, banc.rita.identifiant());
            assertThat(fiches).hasSize(2);
            assertThat(fiches).filteredOn(fiche -> fiche.identifiant().equals(originale)).singleElement()
                    .satisfies(fiche -> {
                        assertThat(fiche.corrigeePar()).isEqualTo(corrective);
                        assertThat(fiche.ficheCorrigee()).isNull();
                        assertThat(fiche.reponses()).containsEntry("CHUTE", "NON");
                        assertThat(fiche.motifDeCorrectionExige()).isTrue();
                    });
            assertThat(fiches).filteredOn(fiche -> fiche.identifiant().equals(corrective)).singleElement()
                    .satisfies(fiche -> {
                        assertThat(fiche.ficheCorrigee()).isEqualTo(originale);
                        assertThat(fiche.motifCorrection()).isEqualTo("Chute rapportée par la fille");
                        assertThat(fiche.corrigeePar()).isNull();
                        assertThat(fiche.auteur()).isEqualTo("inf.essai");
                    });
        }

        @Test
        @DisplayName("deux corrections : l'originale est marquée corrigée par la plus récente")
        void corrigeeDeuxFois() {
            UUID originale = ficheRemplie();
            corriger(banc.infirmiere, originale, "Première");
            UUID seconde = banc.remplir.corriger(banc.infirmiere, new RemplirUnFormulaire.Correction(
                    banc.rita.identifiant(), originale, Map.of("CHUTE", "OUI"), "Seconde"));

            assertThat(banc.remplir.fiches(banc.infirmiere, banc.rita.identifiant()))
                    .filteredOn(fiche -> fiche.identifiant().equals(originale)).singleElement()
                    .satisfies(fiche -> assertThat(fiche.corrigeePar()).isEqualTo(seconde));
        }

        @Test
        @DisplayName("refus : motif exigé absent, fiche inconnue ou d'un autre usager, fiche d'usager, champ non autorisé")
        void refus() {
            UUID originale = ficheRemplie();
            assertThatThrownBy(() -> corriger(banc.infirmiere, originale, null))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("motif est obligatoire");
            assertThatThrownBy(() -> corriger(banc.infirmiere, UUID.randomUUID(), "Erreur"))
                    .isInstanceOf(RessourceIntrouvable.class);
            ca.vinaitsolution.telesoin.domain.usager.Usager autre = ca.vinaitsolution.telesoin.domain.usager.Usager
                    .inscrire(ICI, new ca.vinaitsolution.telesoin.domain.usager.Usager.Identite(
                            new ca.vinaitsolution.telesoin.domain.partage.NumeroAssuranceMaladie("LAVJ50010111"),
                            "Lavoie", "Jean", java.time.LocalDate.of(1950, 1, 1), null, null),
                            ca.vinaitsolution.telesoin.domain.usager.SourceUsager.SAISIE_MANUELLE, MAINTENANT, "x");
            banc.usagers.enregistrer(autre);
            assertThatThrownBy(() -> banc.remplir.corriger(banc.infirmiere, new RemplirUnFormulaire.Correction(
                    autre.identifiant(), originale, Map.of("CHUTE", "OUI"), "Erreur")))
                    .isInstanceOf(RessourceIntrouvable.class);
            banc.formulaires.versions.add(new VersionQuestionnaire("SYMPTOMES", 1, "Symptômes",
                    List.of(Question.ouiNon("TOUX", "Toux?", true)), List.of(), Instant.EPOCH, Destination.USAGER));
            UUID reponseDeLUsager = UUID.randomUUID();
            banc.formulaires.enregistrerReponse(new ca.vinaitsolution.telesoin.domain.questionnaire.ReponseQuestionnaire(
                    reponseDeLUsager, banc.rita.identifiant(), ICI, "SYMPTOMES", 1, MAINTENANT, "rita",
                    ca.vinaitsolution.telesoin.domain.partage.ModeCollecte.SAISIE_USAGER, Map.of("TOUX", "NON")));
            assertThatThrownBy(() -> corriger(banc.infirmiere, reponseDeLUsager, "Erreur"))
                    .isInstanceOf(RessourceIntrouvable.class);
            assertThatThrownBy(() -> banc.remplir.corriger(banc.infirmiere, new RemplirUnFormulaire.Correction(
                    new IdentifiantUsager(UUID.randomUUID()), originale, Map.of(), "Erreur")))
                    .isInstanceOf(RessourceIntrouvable.class);
            banc.reserverLeFormulaire(GRILLE, "INFIRMIERE", true);
            assertThatThrownBy(() -> corriger(banc.travailleuseSociale, originale, "Erreur"))
                    .isInstanceOf(ChampDExerciceNonAutorise.class);
            assertThat(banc.corrections.contenu).isEmpty();
        }

        @Test
        @DisplayName("un formulaire réservé n'est offert qu'au champ autorisé, et ne se remplit pas hors de lui")
        void formulaireReserve() {
            banc.reserverLeFormulaire(GRILLE, "INFIRMIERE", false);

            assertThat(banc.remplir.offerts(banc.travailleuseSociale)).isEmpty();
            assertThat(banc.remplir.offerts(banc.infirmiere)).extracting(VersionQuestionnaire::code).containsExactly(GRILLE);
            assertThatThrownBy(() -> banc.remplir.remplir(banc.travailleuseSociale, new RemplirUnFormulaire.Commande(
                    banc.rita.identifiant(), GRILLE, Map.of("CHUTE", "NON"))))
                    .isInstanceOf(ChampDExerciceNonAutorise.class);
            UUID originale = ficheRemplie();
            assertThat(corriger(banc.infirmiere, originale, null)).isNotNull();
        }
    }

    @Test
    @DisplayName("sans registre, aucune règle : tout est ouvert, le motif est exigé")
    void aucuneRegle() {
        assertThat(ReglesDeConsignation.AUCUNE.estOuverte(banc.travailleuseSociale, NatureDeConsignation.TYPE_DE_NOTE,
                "x")).isTrue();
        assertThat(ReglesDeConsignation.AUCUNE.exigerOuverte(banc.travailleuseSociale,
                NatureDeConsignation.FICHE_DE_FORMULAIRE, GRILLE).motifDeCorrectionExige()).isTrue();
        assertThat(ReglesDeConsignation.AUCUNE.champsDe(banc.infirmiere).valeurs()).isEmpty();
    }
}
