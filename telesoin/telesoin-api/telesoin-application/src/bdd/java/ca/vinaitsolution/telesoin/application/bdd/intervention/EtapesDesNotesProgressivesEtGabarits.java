package ca.vinaitsolution.telesoin.application.bdd.intervention;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import ca.vinaitsolution.telesoin.application.doubles.ConsignationDEssai;
import ca.vinaitsolution.telesoin.application.doubles.DepotsEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.NotesProgressivesEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.PorteesDEssai;
import ca.vinaitsolution.telesoin.application.intervention.DefinirLesGabaritsDeNotes;
import ca.vinaitsolution.telesoin.application.intervention.RedigerUneNote;
import ca.vinaitsolution.telesoin.application.questionnaire.CiblerUnFormulaire;
import ca.vinaitsolution.telesoin.application.questionnaire.DimensionsDeCiblage;
import ca.vinaitsolution.telesoin.domain.exercice.ChampDExerciceNonAutorise;
import ca.vinaitsolution.telesoin.domain.intervention.BrouillonDeNote;
import ca.vinaitsolution.telesoin.domain.intervention.GabaritDeNote;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.questionnaire.Applicabilite;
import ca.vinaitsolution.telesoin.domain.questionnaire.SituationDeSaisie;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import io.cucumber.java.fr.Alors;
import io.cucumber.java.fr.Etantdonné;
import io.cucumber.java.fr.Quand;
import java.util.Map;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * Étapes de « Rédiger une note progressivement, depuis un gabarit ciblé » (US-421, lot D4, CE-01 à CE-10),
 * sur le banc {@link ConsignationDEssai} : doubles en mémoire, horloge fixe.
 */
public class EtapesDesNotesProgressivesEtGabarits {

    private static final String QUI = "(l'infirmière|la travailleuse sociale)";

    private ConsignationDEssai banc;
    private NotesProgressivesEnMemoire.Brouillons brouillons;
    private NotesProgressivesEnMemoire.Gabarits gabarits;
    private RedigerUneNote rediger;
    private DefinirLesGabaritsDeNotes definir;
    private SituationDeSaisie situation = SituationDeSaisie.inconnue();
    private BrouillonDeNote brouillon;
    private List<GabaritDeNote> proposes;
    private Throwable refus;
    private final ContexteAutorisation pilote = new ContexteAutorisation("pilote", ConsignationDEssai.ICI, Set.of(),
            EnumSet.of(Role.ROLE_TS_PILOTAGE));

    @Etantdonné("une infirmière et une travailleuse sociale qui rédigent au dossier de Rita")
    public void banc() {
        banc = new ConsignationDEssai().avecLesChampsAttribues();
        brouillons = new NotesProgressivesEnMemoire.Brouillons(banc.interventions);
        gabarits = new NotesProgressivesEnMemoire.Gabarits();
        rediger = new RedigerUneNote(new RedigerUneNote.Ports(brouillons, gabarits,
                new NotesProgressivesEnMemoire.RetraitsDeGabarits(), (contexte, usager, declare) -> situation,
                PorteesDEssai.duDossier(new DepotsEnMemoire.Consentements(), ConsignationDEssai.HORLOGE)),
                banc.documenter, UUID::randomUUID, ConsignationDEssai.HORLOGE);
        definir = new DefinirLesGabaritsDeNotes(gabarits, new CiblerUnFormulaire(
                new DepotsEnMemoire.RedactionQuestionnaires(), new DimensionsDeCiblage(banc.referentiels.consultation(),
                new DepotsEnMemoire.Organisation(), etablissement -> Map.of()), ConsignationDEssai.HORLOGE), banc.referentiels.consultation(),
                UUID::randomUUID, ConsignationDEssai.HORLOGE);
    }

    private ContexteAutorisation personne(String qui) {
        return qui.startsWith("l'infirmière") ? banc.infirmiere : banc.travailleuseSociale;
    }

    @Etantdonné("^" + QUI + " ouvre un brouillon et y enregistre \"([^\"]*)\"$")
    public void ouvrirEtEnregistrer(String qui, String texte) {
        brouillon = rediger.ouvrir(personne(qui), banc.rita.identifiant(), new RedigerUneNote.Ouverture(null, null));
        rediger.enregistrer(personne(qui), banc.rita.identifiant(), brouillon.identifiant(),
                new BrouillonDeNote.Contenu(null, texte, null, null));
    }

    @Etantdonné("^" + QUI + " ouvre un brouillon complet \"([^\"]*)\"$")
    public void ouvrirComplet(String qui, String texte) {
        brouillon = rediger.ouvrir(personne(qui), banc.rita.identifiant(), new RedigerUneNote.Ouverture(null, null));
        rediger.enregistrer(personne(qui), banc.rita.identifiant(), brouillon.identifiant(), new BrouillonDeNote.Contenu(
                new IdentifiantValeur(banc.typeDeNote("APPEL_TELEPHONIQUE")), texte, 15, null));
    }

    @Etantdonné("l'administration a réservé le type {string} au champ {string}")
    public void reserver(String type, String champ) {
        banc.reserverLeType(type, champ, true);
    }

    @Quand("^" + QUI + " inscrit son brouillon$")
    public void inscrire(String qui) {
        refus = catchThrowable(() -> rediger.inscrire(personne(qui), banc.rita.identifiant(), brouillon.identifiant()));
    }

    @Quand("^" + QUI + " supprime son brouillon$")
    public void supprimer(String qui) {
        rediger.supprimer(personne(qui), banc.rita.identifiant(), brouillon.identifiant());
    }

    @Alors("^les brouillons de " + QUI + " comptent (\\d+) brouillon$")
    public void compter(String qui, int nombre) {
        assertThat(rediger.mesBrouillons(personne(qui), banc.rita.identifiant())).hasSize(nombre);
    }

    @Alors("^les brouillons de " + QUI + " comptent (\\d+) brouillon au texte \"([^\"]*)\"$")
    public void compterAuTexte(String qui, int nombre, String texte) {
        assertThat(rediger.mesBrouillons(personne(qui), banc.rita.identifiant())).hasSize(nombre)
                .allSatisfy(lu -> assertThat(lu.contenu().texte()).isEqualTo(texte));
    }

    @Alors("le brouillon de l'infirmière est introuvable pour la travailleuse sociale")
    public void introuvable() {
        assertThat(catchThrowable(() -> rediger.reprendre(banc.travailleuseSociale, banc.rita.identifiant(),
                brouillon.identifiant()))).isInstanceOf(RessourceIntrouvable.class);
    }

    @Alors("le dossier de Rita compte {int} note")
    public void notes(int nombre) {
        assertThat(banc.interventions.contenu).hasSize(nombre);
    }

    @Alors("le dossier de Rita compte {int} note au texte {string}")
    public void notesAuTexte(int nombre, String texte) {
        assertThat(banc.interventions.contenu).hasSize(nombre)
                .allSatisfy(note -> assertThat(note.resume()).isEqualTo(texte));
    }

    @Alors("l'inscription est refusée par le champ d'exercice")
    public void refuseeParLeChamp() {
        assertThat(refus).isInstanceOf(ChampDExerciceNonAutorise.class);
    }

    @Etantdonné("les gabarits {string} universel, {string} ciblé sur la profession {string} et {string} retiré")
    public void gabarits(String universel, String cible, String profession, String retire) {
        definir.definir(pilote, universel, definition(Applicabilite.UNIVERSELLE, true));
        definir.definir(pilote, cible, definition(new Applicabilite(Set.of(profession), Set.of(), Set.of(), Set.of(),
                Set.of(), Set.of()), true));
        definir.definir(pilote, retire, definition(Applicabilite.UNIVERSELLE, false));
    }

    @Quand("^" + QUI + ", de profession \"([^\"]*)\", demande les gabarits proposés$")
    public void demanderLesGabarits(String qui, String profession) {
        situation = professionDeclaree(profession);
        proposes = rediger.gabaritsProposes(personne(qui), banc.rita.identifiant(), null);
    }

    @Quand("^" + QUI + ", de profession \"([^\"]*)\", ouvre un brouillon depuis \"([^\"]*)\"$")
    public void ouvrirDepuis(String qui, String profession, String gabarit) {
        situation = professionDeclaree(profession);
        refus = catchThrowable(() -> brouillon = rediger.ouvrir(personne(qui), banc.rita.identifiant(),
                new RedigerUneNote.Ouverture(gabarit, null)));
    }

    @Quand("le pilotage définit un gabarit {string} ciblé sur la profession {string}")
    public void definirInconnu(String code, String profession) {
        refus = catchThrowable(() -> definir.definir(pilote, code, definition(new Applicabilite(Set.of(profession),
                Set.of(), Set.of(), Set.of(), Set.of(), Set.of()), true)));
    }

    @Alors("les gabarits proposés sont {string}")
    public void proposes(String attendus) {
        assertThat(proposes).extracting(GabaritDeNote::code)
                .containsExactlyInAnyOrder(attendus.split(", "));
    }

    @Alors("l'ouverture du brouillon est refusée : {string}")
    public void ouvertureDuBrouillonRefusee(String extrait) {
        assertThat(refus).isInstanceOf(RegleMetierViolee.class).hasMessageContaining(extrait);
    }

    @Alors("le brouillon ouvert porte le texte du gabarit")
    public void amorce() {
        assertThat(refus).isNull();
        assertThat(brouillon.contenu().texte()).isEqualTo("Constat :\nSuite :");
        assertThat(brouillon.gabarit()).hasValueSatisfying(utilise -> assertThat(utilise.code()).isEqualTo("INFIRMIERES"));
    }

    @Alors("la définition est refusée : {string}")
    public void definitionRefusee(String extrait) {
        assertThat(refus).isInstanceOf(RegleMetierViolee.class).hasMessageContaining(extrait);
    }

    private static GabaritDeNote.Definition definition(Applicabilite applicabilite, boolean actif) {
        return new GabaritDeNote.Definition("Gabarit d'essai", null, "Constat :\nSuite :", applicabilite, actif);
    }

    private static SituationDeSaisie professionDeclaree(String code) {
        return new SituationDeSaisie(Optional.of(code), Set.of(), Set.of(), Set.of(), Optional.empty(),
                Optional.empty());
    }
}
