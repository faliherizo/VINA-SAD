package ca.vinaitsolution.telesoin.application.bdd.intervention;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import ca.vinaitsolution.telesoin.application.doubles.ConsignationDEssai;
import ca.vinaitsolution.telesoin.application.doubles.DepotsEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.NotesProgressivesEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.PorteesDEssai;
import ca.vinaitsolution.telesoin.application.intervention.DefinirLesGabaritsDeNotes;
import ca.vinaitsolution.telesoin.application.intervention.RedigerUneNote;
import ca.vinaitsolution.telesoin.application.intervention.VersionsDesGabaritsDeNotes;
import ca.vinaitsolution.telesoin.application.questionnaire.CiblerUnFormulaire;
import ca.vinaitsolution.telesoin.application.questionnaire.DimensionsDeCiblage;
import ca.vinaitsolution.telesoin.domain.intervention.BrouillonDeNote;
import ca.vinaitsolution.telesoin.domain.intervention.GabaritDeNote;
import ca.vinaitsolution.telesoin.domain.intervention.GabaritUtilise;
import ca.vinaitsolution.telesoin.domain.intervention.VersionDeGabarit;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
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
import java.time.Duration;
import java.time.Instant;
import java.util.EnumSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Étapes de « Gabarits de note au cycle des formulaires » (US-615, CE-01 à CE-09), sur le banc
 * {@link ConsignationDEssai} : doubles en mémoire, horloge fixe.
 */
public class EtapesDuCycleDesGabaritsDeNote {

    private static final String TEXTE = "Constat :\nSuite :";

    private ConsignationDEssai banc;
    private NotesProgressivesEnMemoire.Gabarits gabarits;
    private RedigerUneNote rediger;
    private DefinirLesGabaritsDeNotes definir;
    private VersionsDesGabaritsDeNotes versions;
    private DefinirLesGabaritsDeNotes.Essai essai;
    private BrouillonDeNote brouillon;
    private Throwable refus;
    private int notesAvant;
    private final ContexteAutorisation pilote = new ContexteAutorisation("pilote", ConsignationDEssai.ICI, Set.of(),
            EnumSet.of(Role.ROLE_TS_PILOTAGE));

    @Etantdonné("le pilotage qui administre les gabarits de notes et une infirmière au dossier de Rita")
    public void banc() {
        banc = new ConsignationDEssai().avecLesChampsAttribues();
        gabarits = new NotesProgressivesEnMemoire.Gabarits();
        NotesProgressivesEnMemoire.RetraitsDeGabarits retraits = new NotesProgressivesEnMemoire.RetraitsDeGabarits();
        rediger = new RedigerUneNote(new RedigerUneNote.Ports(new NotesProgressivesEnMemoire.Brouillons(
                banc.interventions), gabarits, retraits, (contexte, usager, declare) -> SituationDeSaisie.inconnue(),
                PorteesDEssai.duDossier(new DepotsEnMemoire.Consentements(), ConsignationDEssai.HORLOGE)),
                banc.documenter, UUID::randomUUID, ConsignationDEssai.HORLOGE);
        definir = new DefinirLesGabaritsDeNotes(gabarits, new CiblerUnFormulaire(
                new DepotsEnMemoire.RedactionQuestionnaires(), new DimensionsDeCiblage(banc.referentiels.consultation(),
                new DepotsEnMemoire.Organisation(), etablissement -> Map.of()), ConsignationDEssai.HORLOGE),
                banc.referentiels.consultation(), UUID::randomUUID, ConsignationDEssai.HORLOGE);
        versions = new VersionsDesGabaritsDeNotes(gabarits, retraits, ConsignationDEssai.HORLOGE);
    }

    private static GabaritDeNote.Definition definition(Applicabilite applicabilite) {
        return new GabaritDeNote.Definition("Visite à domicile", null, TEXTE, applicabilite, true);
    }

    private static SituationDeSaisie profession(String code) {
        return new SituationDeSaisie(Optional.of(code), Set.of(), Set.of(), Set.of(), Optional.empty(),
                Optional.empty());
    }

    @Etantdonné("le gabarit {string} publié en version 1")
    public void publie(String code) {
        definir.definir(pilote, code, definition(null));
    }

    @Quand("le pilotage essaie le gabarit {string} ciblé sur {string} pour une profession {string}")
    public void essayer(String code, String cible, String exemple) {
        essai = definir.essayer(pilote, code, definition(new Applicabilite(Set.of(cible), Set.of(), Set.of(),
                Set.of(), Set.of(), Set.of())), profession(exemple));
    }

    @Etantdonné("le pilotage retire la version {int} de {string} aussitôt, motif {string}")
    public void retirer(int version, String code, String motif) {
        refus = catchThrowable(() -> versions.retirer(pilote,
                new VersionsDesGabaritsDeNotes.Commande(code, version, null, motif)));
    }

    @Quand("le pilotage retire la version {int} de {string} à compter du lendemain, motif {string}")
    public void retirerLeLendemain(int version, String code, String motif) {
        Instant demain = ConsignationDEssai.MAINTENANT.plus(Duration.ofDays(1));
        versions.retirer(pilote, new VersionsDesGabaritsDeNotes.Commande(code, version, demain, motif));
    }

    @Quand("l'infirmière tente de retirer la version {int} de {string}")
    public void retirerSansPermission(int version, String code) {
        refus = catchThrowable(() -> versions.retirer(banc.infirmiere,
                new VersionsDesGabaritsDeNotes.Commande(code, version, null, "Motif")));
    }

    @Quand("le pilotage publie de nouveau {string}")
    public void republier(String code) {
        definir.definir(pilote, code, definition(null));
    }

    @Etantdonné("l'infirmière ouvre un brouillon depuis {string}")
    public void ouvrir(String code) {
        brouillon = rediger.ouvrir(banc.infirmiere, banc.rita.identifiant(), new RedigerUneNote.Ouverture(code, null));
    }

    @Quand("l'infirmière complète et inscrit son brouillon")
    public void inscrire() {
        notesAvant = banc.interventions.contenu.size();
        rediger.enregistrer(banc.infirmiere, banc.rita.identifiant(), brouillon.identifiant(),
                new BrouillonDeNote.Contenu(new IdentifiantValeur(banc.typeDeNote("APPEL_TELEPHONIQUE")),
                        brouillon.contenu().texte(), 20, null));
        rediger.inscrire(banc.infirmiere, banc.rita.identifiant(), brouillon.identifiant());
    }

    @Alors("l'essai rend la version {int}, proposée, amorcée du texte du gabarit")
    public void essaiPropose(int version) {
        assertThat(essai.version().version()).isEqualTo(version);
        assertThat(essai.estPropose()).isTrue();
        assertThat(essai.amorce().texte()).isEqualTo(TEXTE);
    }

    @Alors("aucun gabarit n'est publié")
    public void aucunPublie() {
        assertThat(gabarits.versions).isEmpty();
    }

    @Alors("l'essai rend une version non proposée, motif {string}")
    public void essaiEcarte(String motif) {
        assertThat(essai.estPropose()).isFalse();
        assertThat(essai.motifs()).anySatisfy(texte -> assertThat(texte).contains(motif));
    }

    @Alors("l'infirmière ne se voit proposer aucun gabarit")
    public void aucunPropose() {
        assertThat(rediger.gabaritsProposes(banc.infirmiere, banc.rita.identifiant(), null)).isEmpty();
    }

    @Alors("l'infirmière se voit proposer {string} en version {int}")
    public void propose(String code, int version) {
        assertThat(rediger.gabaritsProposes(banc.infirmiere, banc.rita.identifiant(), null)).singleElement()
                .satisfies(gabarit -> {
                    assertThat(gabarit.code()).isEqualTo(code);
                    assertThat(gabarit.version()).isEqualTo(version);
                });
    }

    @Alors("l'ouverture d'un brouillon depuis {string} est refusée : {string}")
    public void ouvertureRefusee(String code, String extrait) {
        assertThat(catchThrowable(() -> rediger.ouvrir(banc.infirmiere, banc.rita.identifiant(),
                new RedigerUneNote.Ouverture(code, null)))).isInstanceOf(RegleMetierViolee.class)
                .hasMessageContaining(extrait);
    }

    @Alors("la liste dit {string} dans l'état {string}, motif {string}")
    public void liste(String code, String etat, String motif) {
        assertThat(versions.lister(pilote)).singleElement().satisfies(version -> {
            assertThat(version.gabarit().code()).isEqualTo(code);
            assertThat(version.etatA(ConsignationDEssai.MAINTENANT).name()).isEqualTo(etat);
            assertThat(version.retrait()).hasValueSatisfying(retrait -> assertThat(retrait.motif()).isEqualTo(motif));
        });
    }

    @Alors("les versions de {string} sont {string}")
    public void etats(String code, String etats) {
        assertThat(versions.versions(pilote, code).stream()
                .map(version -> version.etatA(ConsignationDEssai.MAINTENANT))
                .map(VersionDeGabarit.Etat::name)
                .collect(Collectors.joining(", "))).isEqualTo(etats);
    }

    @Alors("le brouillon cite {string} en version {int} et garde le texte du gabarit")
    public void brouillonIntact(String code, int version) {
        assertThat(brouillon.gabarit()).contains(new GabaritUtilise(code, version));
        assertThat(banc.interventions.contenu.getLast().resume()).isEqualTo(TEXTE);
    }

    @Alors("le dossier de Rita compte une note de plus")
    public void uneNoteDePlus() {
        assertThat(banc.interventions.contenu).hasSize(notesAvant + 1);
    }

    @Alors("le retrait est refusé : {string}")
    public void retraitRefuse(String extrait) {
        assertThat(refus).isInstanceOf(RegleMetierViolee.class).hasMessageContaining(extrait);
    }

    @Alors("le retrait est refusé faute de permission")
    public void retraitInterdit() {
        assertThat(refus).isInstanceOf(AccesRefuse.class);
    }

    @Alors("le retrait est refusé : version introuvable")
    public void retraitIntrouvable() {
        assertThat(refus).isInstanceOf(RessourceIntrouvable.class);
    }
}
