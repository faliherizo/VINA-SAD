package ca.vinaitsolution.telesoin.application.intervention;

import static ca.vinaitsolution.telesoin.application.doubles.ConsignationDEssai.HORLOGE;
import static ca.vinaitsolution.telesoin.application.doubles.ConsignationDEssai.ICI;
import static ca.vinaitsolution.telesoin.application.doubles.ConsignationDEssai.MAINTENANT;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.application.doubles.ConsignationDEssai;
import ca.vinaitsolution.telesoin.application.doubles.DepotsEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.NotesProgressivesEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.PorteesDEssai;
import ca.vinaitsolution.telesoin.application.questionnaire.CiblerUnFormulaire;
import ca.vinaitsolution.telesoin.application.questionnaire.DimensionsDeCiblage;
import ca.vinaitsolution.telesoin.domain.intervention.BrouillonDeNote;
import ca.vinaitsolution.telesoin.domain.intervention.NoteIntervention;
import ca.vinaitsolution.telesoin.domain.intervention.GabaritDeNote;
import ca.vinaitsolution.telesoin.domain.intervention.StatutDeBrouillon;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.Pagination;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.partage.UsagerHorsDeLEtablissement;
import ca.vinaitsolution.telesoin.domain.questionnaire.Applicabilite;
import ca.vinaitsolution.telesoin.domain.questionnaire.SituationDeSaisie;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import java.util.Map;
import java.util.EnumSet;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/** Rédaction progressive des notes et gabarits ciblés (critères 4.5 et 4.9 du Devis, ADR-0057). */
@DisplayName("Rédiger une note progressivement, depuis un gabarit ciblé")
class RedigerUneNoteTest {

    private final ConsignationDEssai essai = new ConsignationDEssai();
    private final NotesProgressivesEnMemoire.Brouillons brouillons =
            new NotesProgressivesEnMemoire.Brouillons(essai.interventions);
    private final NotesProgressivesEnMemoire.Gabarits gabarits = new NotesProgressivesEnMemoire.Gabarits();
    private SituationDeSaisie situation = SituationDeSaisie.inconnue();
    private final RedigerUneNote rediger = new RedigerUneNote(new RedigerUneNote.Ports(brouillons, gabarits,
            (contexte, usager, declare) -> situation,
            PorteesDEssai.duDossier(new DepotsEnMemoire.Consentements(), essai.usagers, HORLOGE)), essai.documenter,
            UUID::randomUUID,
            HORLOGE);
    private final ContexteAutorisation pilote = new ContexteAutorisation("pilote", ICI, Set.of(),
            EnumSet.of(Role.ROLE_TS_PILOTAGE));
    private final DefinirLesGabaritsDeNotes definir = new DefinirLesGabaritsDeNotes(gabarits,
            new CiblerUnFormulaire(new DepotsEnMemoire.RedactionQuestionnaires(),
                    new DimensionsDeCiblage(essai.referentiels.consultation(), new DepotsEnMemoire.Organisation(),
                            etablissement -> Map.of()), HORLOGE), essai.referentiels.consultation(), UUID::randomUUID,
            HORLOGE);

    private IdentifiantUsager rita() {
        return essai.rita.identifiant();
    }

    private BrouillonDeNote.Contenu complet() {
        return new BrouillonDeNote.Contenu(new IdentifiantValeur(essai.typeDeNote("APPEL_TELEPHONIQUE")),
                "Appel de suivi : saturation stable.", 15, null);
    }

    private BrouillonDeNote ouvrirVide(ContexteAutorisation qui) {
        return rediger.ouvrir(qui, rita(), new RedigerUneNote.Ouverture(null, null));
    }

    private GabaritDeNote.Definition definition(Applicabilite applicabilite, UUID type, boolean actif) {
        return new GabaritDeNote.Definition("Visite à domicile", type == null ? null : new IdentifiantValeur(type),
                "Constat :\nSuite :", applicabilite, actif);
    }

    private static Applicabilite professions(String... codes) {
        return new Applicabilite(Set.of(codes), Set.of(), Set.of(), Set.of(), Set.of(), Set.of());
    }

    private static SituationDeSaisie professionDeclaree(String code) {
        return new SituationDeSaisie(Optional.of(code), Set.of(), Set.of(), Set.of(), Optional.empty(),
                Optional.empty());
    }

    @Nested
    @DisplayName("Brouillon")
    class Brouillon {

        @Test
        @DisplayName("s'ouvre, s'enregistre et se reprend par son auteur")
        void ouvrirEnregistrerReprendre() {
            BrouillonDeNote ouvert = ouvrirVide(essai.infirmiere);

            rediger.enregistrer(essai.infirmiere, rita(), ouvert.identifiant(),
                    new BrouillonDeNote.Contenu(null, "Début de note", null, null));

            assertThat(rediger.mesBrouillons(essai.infirmiere, rita())).singleElement()
                    .satisfies(brouillon -> assertThat(brouillon.contenu().texte()).isEqualTo("Début de note"));
            assertThat(rediger.reprendre(essai.infirmiere, rita(), ouvert.identifiant()).gabarit()).isEmpty();
            assertThat(ouvrirVide(essai.infirmiere).gabarit()).isEmpty();
        }

        @Test
        @DisplayName("ne s'ouvre pas depuis un établissement où l'usager n'est pas inscrit (C-2026-006)")
        void horsDeLEtablissement() {
            ContexteAutorisation dAilleurs = new ContexteAutorisation("inf.abitibi",
                    IdentifiantEtablissement.abitibiTemiscamingue(), Set.of(), EnumSet.of(Role.ROLE_TS_INTERVENANT));

            assertThatThrownBy(() -> ouvrirVide(dAilleurs)).isInstanceOf(UsagerHorsDeLEtablissement.class)
                    .hasMessage("Usager introuvable.");
            assertThatThrownBy(() -> essai.documenter.consigner(dAilleurs, new DocumenterUneIntervention.CommandeNote(
                    rita(), essai.typeDeNote("APPEL_TELEPHONIQUE"), "Appel", 10, null, null, null)))
                    .as("ni une note écrite d'un trait").isInstanceOf(UsagerHorsDeLEtablissement.class);
            assertThat(brouillons.enCoursDe(dAilleurs, rita(), "inf.abitibi", 10)).isEmpty();
            assertThat(essai.interventions.contenu).as("aucune ligne orpheline").isEmpty();
        }

        @Test
        @DisplayName("n'existe pas pour une autre personne, ni sous un autre usager")
        void invisibleAuxAutres() {
            BrouillonDeNote ouvert = ouvrirVide(essai.infirmiere);

            assertThat(rediger.mesBrouillons(essai.travailleuseSociale, rita())).isEmpty();
            assertThatThrownBy(() -> rediger.reprendre(essai.travailleuseSociale, rita(), ouvert.identifiant()))
                    .isInstanceOf(RessourceIntrouvable.class);
            assertThatThrownBy(() -> rediger.supprimer(essai.travailleuseSociale, rita(), ouvert.identifiant()))
                    .isInstanceOf(RessourceIntrouvable.class);
            assertThatThrownBy(() -> rediger.reprendre(essai.infirmiere, new IdentifiantUsager(UUID.randomUUID()),
                    ouvert.identifiant())).isInstanceOf(RessourceIntrouvable.class);
            assertThat(essai.interventions.contenu).isEmpty();
        }

        @Test
        @DisplayName("exige la permission de consigner")
        void permission() {
            assertThatThrownBy(() -> ouvrirVide(pilote)).isInstanceOf(AccesRefuse.class);
        }

        @Test
        @DisplayName("refuse l'inscription d'un brouillon incomplet, et le garde")
        void inscriptionIncomplete() {
            BrouillonDeNote ouvert = ouvrirVide(essai.infirmiere);

            assertThatThrownBy(() -> rediger.inscrire(essai.infirmiere, rita(), ouvert.identifiant()))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("le type de note");
            assertThat(rediger.mesBrouillons(essai.infirmiere, rita())).hasSize(1);
        }

        @Test
        @DisplayName("s'inscrit en note par un geste explicite, réalisée à son ouverture")
        void inscription() {
            BrouillonDeNote ouvert = ouvrirVide(essai.infirmiere);
            rediger.enregistrer(essai.infirmiere, rita(), ouvert.identifiant(), complet());

            String note = rediger.inscrire(essai.infirmiere, rita(), ouvert.identifiant());

            assertThat(essai.documenter.notesDe(essai.infirmiere, rita(), Pagination.premiere()).elements())
                    .singleElement().satisfies(vue -> {
                        assertThat(vue.identifiant()).isEqualTo(note);
                        assertThat(vue.resume()).isEqualTo("Appel de suivi : saturation stable.");
                        assertThat(vue.realiseeA()).isEqualTo(MAINTENANT);
                        assertThat(vue.auteur()).isEqualTo("inf.essai");
                    });
            assertThat(brouillons.contenu.get(ouvert.identifiant()).statut()).isEqualTo(StatutDeBrouillon.INSCRIT);
            assertThat(rediger.mesBrouillons(essai.infirmiere, rita())).isEmpty();
        }

        @Test
        @DisplayName("garde le service choisi et le transmet à la note inscrite (critère 3.6)")
        void inscriptionAuService() {
            UUID soins = essai.referentiels.valeur(ICI, NoteIntervention.REFERENTIEL_DU_SERVICE, "SOINS_INFIRMIERS");
            BrouillonDeNote ouvert = ouvrirVide(essai.infirmiere);
            BrouillonDeNote.Contenu complet = complet();
            rediger.enregistrer(essai.infirmiere, rita(), ouvert.identifiant(), new BrouillonDeNote.Contenu(
                    complet.type(), complet.texte(), complet.dureeMinutes(), null, new IdentifiantValeur(soins)));
            assertThat(rediger.reprendre(essai.infirmiere, rita(), ouvert.identifiant()).contenu().service())
                    .isEqualTo(new IdentifiantValeur(soins));

            rediger.inscrire(essai.infirmiere, rita(), ouvert.identifiant());

            assertThat(essai.documenter.notesDe(essai.infirmiere, rita(), Pagination.premiere()).elements())
                    .singleElement().satisfies(vue -> assertThat(vue.service().libelle()).isEqualTo("Soins infirmiers"));
        }

        @Test
        @DisplayName("ne s'inscrit pas d'un type que le champ d'exercice n'ouvre pas, et reste en cours")
        void inscriptionRefuseeParLeChamp() {
            essai.avecLesChampsAttribues().reserverLeType("APPEL_TELEPHONIQUE", "INFIRMIERE", true);
            BrouillonDeNote ouvert = ouvrirVide(essai.travailleuseSociale);
            rediger.enregistrer(essai.travailleuseSociale, rita(), ouvert.identifiant(), complet());

            assertThatThrownBy(() -> rediger.inscrire(essai.travailleuseSociale, rita(), ouvert.identifiant()))
                    .isInstanceOf(AccesRefuse.class);
            assertThat(rediger.mesBrouillons(essai.travailleuseSociale, rita())).hasSize(1);
            assertThat(essai.interventions.contenu).isEmpty();
        }

        @Test
        @DisplayName("se supprime par son auteur et quitte la liste des brouillons")
        void suppression() {
            BrouillonDeNote ouvert = ouvrirVide(essai.infirmiere);

            rediger.supprimer(essai.infirmiere, rita(), ouvert.identifiant());

            assertThat(rediger.mesBrouillons(essai.infirmiere, rita())).isEmpty();
            assertThat(rediger.reprendre(essai.infirmiere, rita(), ouvert.identifiant()).statut())
                    .isEqualTo(StatutDeBrouillon.SUPPRIME);
        }
    }

    @Nested
    @DisplayName("Gabarits")
    class Gabarits {

        @Test
        @DisplayName("se définissent par la configuration des outils cliniques, en versions")
        void definitionEnVersions() {
            GabaritDeNote v1 = definir.definir(pilote, "VISITE", definition(professions("INFIRMIERE"),
                    essai.typeDeNote("APPEL_TELEPHONIQUE"), true));
            GabaritDeNote v2 = definir.definir(pilote, "VISITE", definition(null, null, false));

            assertThat(v1.version()).isOne();
            assertThat(v2.version()).isEqualTo(2);
            assertThat(definir.lister(pilote)).singleElement().isEqualTo(v2);
            assertThatThrownBy(() -> definir.lister(essai.infirmiere)).isInstanceOf(AccesRefuse.class);
            assertThatThrownBy(() -> definir.definir(essai.infirmiere, "X", definition(null, null, true)))
                    .isInstanceOf(AccesRefuse.class);
        }

        @Test
        @DisplayName("refusent un code de ciblage ou un type inconnus de l'établissement")
        void validation() {
            assertThatThrownBy(() -> definir.definir(pilote, "VISITE", definition(professions("INCONNUE"), null,
                    true))).isInstanceOf(RegleMetierViolee.class).hasMessageContaining("INCONNUE");
            assertThatThrownBy(() -> definir.definir(pilote, "VISITE", definition(null, UUID.randomUUID(), true)))
                    .isInstanceOf(RessourceIntrouvable.class);
            assertThat(gabarits.versions).isEmpty();
        }

        @Test
        @DisplayName("sont proposés selon la situation et le type que le champ d'exercice ouvre")
        void proposes() {
            essai.avecLesChampsAttribues().reserverLeType("APPEL_TELEPHONIQUE", "INFIRMIERE", true);
            definir.definir(pilote, "APPEL", definition(null, essai.typeDeNote("APPEL_TELEPHONIQUE"), true));
            definir.definir(pilote, "LIBRE", definition(null, null, true));
            definir.definir(pilote, "INFIRMIERES", definition(professions("INFIRMIERE"), null, true));
            definir.definir(pilote, "RETIRE", definition(null, null, false));
            situation = professionDeclaree("INFIRMIERE");

            assertThat(rediger.gabaritsProposes(essai.infirmiere, rita(), null)).extracting(GabaritDeNote::code)
                    .containsExactlyInAnyOrder("APPEL", "LIBRE", "INFIRMIERES");
            situation = professionDeclaree("TRAVAILLEUR_SOCIAL");
            assertThat(rediger.gabaritsProposes(essai.travailleuseSociale, rita(), null))
                    .extracting(GabaritDeNote::code).containsExactly("LIBRE");
        }

        @Test
        @DisplayName("amorcent le brouillon, s'ils s'appliquent à la situation")
        void ouvertureDepuisUnGabarit() {
            definir.definir(pilote, "INFIRMIERES", definition(professions("INFIRMIERE"),
                    essai.typeDeNote("APPEL_TELEPHONIQUE"), true));

            assertThatThrownBy(() -> rediger.ouvrir(essai.infirmiere, rita(),
                    new RedigerUneNote.Ouverture("INFIRMIERES", null))).isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("profession");
            assertThatThrownBy(() -> rediger.ouvrir(essai.infirmiere, rita(),
                    new RedigerUneNote.Ouverture("INCONNU", null))).isInstanceOf(RessourceIntrouvable.class);

            situation = professionDeclaree("INFIRMIERE");
            BrouillonDeNote amorce = rediger.ouvrir(essai.infirmiere, rita(),
                    new RedigerUneNote.Ouverture(" INFIRMIERES ", "DOMICILE"));
            assertThat(amorce.gabarit()).contains("INFIRMIERES");
            assertThat(amorce.contenu().texte()).isEqualTo("Constat :\nSuite :");
            assertThat(rediger.ouvrir(essai.infirmiere, rita(), new RedigerUneNote.Ouverture("  ", null)).gabarit())
                    .isEmpty();
        }
    }
}
