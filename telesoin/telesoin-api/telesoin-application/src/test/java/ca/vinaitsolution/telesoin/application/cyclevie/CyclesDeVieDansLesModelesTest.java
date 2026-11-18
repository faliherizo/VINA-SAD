package ca.vinaitsolution.telesoin.application.cyclevie;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.application.doubles.CyclesDeVieDEssai;
import ca.vinaitsolution.telesoin.application.modele.ContratDUnVoletDeModele;
import ca.vinaitsolution.telesoin.domain.cyclevie.DefinitionDeCycleDeVie;
import ca.vinaitsolution.telesoin.domain.cyclevie.EtatDuCycle;
import ca.vinaitsolution.telesoin.domain.cyclevie.TransitionDuCycle;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.plateforme.CycleDeModele;
import ca.vinaitsolution.telesoin.domain.plateforme.RapportDApplication.Issue;
import ca.vinaitsolution.telesoin.domain.plateforme.RapportDApplication.Ligne;
import ca.vinaitsolution.telesoin.domain.plateforme.VoletDeModele;
import ca.vinaitsolution.telesoin.domain.plateforme.VoletDeModele.Application;
import ca.vinaitsolution.telesoin.domain.tache.CycleDeVieDesTaches;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("Cycles de vie dans les modèles de paramétrage (DYN-06, DYN-08)")
class CyclesDeVieDansLesModelesTest extends ContratDUnVoletDeModele<CycleDeModele> {

    private static final String TACHE = CycleDeVieDesTaches.OBJET;
    private static final String PERMISSION = CyclesDeVieDEssai.PERMISSION_DES_TACHES;

    private final CyclesDeVieDEssai essai = new CyclesDeVieDEssai();
    private final CyclesDeVieDansLesModeles volet = new CyclesDeVieDansLesModeles(essai.cycles());

    /** Le cycle par défaut, plus une attente du médecin de nature « en cours ». */
    private static DefinitionDeCycleDeVie.Contenu avecAttenteDuMedecin() {
        DefinitionDeCycleDeVie.Contenu defaut = CycleDeVieDesTaches.DECLARATION.parDefaut();
        List<EtatDuCycle> etats = new ArrayList<>(defaut.etats());
        etats.add(new EtatDuCycle("ATTENTE_MEDECIN", "En attente du médecin", "EN_COURS"));
        List<TransitionDuCycle> transitions = new ArrayList<>(defaut.transitions());
        transitions.add(new TransitionDuCycle("ATTENDRE", "Attendre le médecin", "EN_COURS", "ATTENTE_MEDECIN",
                PERMISSION, false));
        transitions.add(new TransitionDuCycle("TERMINER", "Terminer", "ATTENTE_MEDECIN", "FAITE", PERMISSION, false));
        return new DefinitionDeCycleDeVie.Contenu("A_FAIRE", etats, transitions);
    }

    @Override
    protected VoletDeModele<CycleDeModele> volet() {
        return volet;
    }

    @Override
    protected void configurer(IdentifiantEtablissement etablissement) {
        essai.cycles().publier(etablissement, TACHE, avecAttenteDuMedecin(), "admin");
    }

    /** Un cycle court, sans état « en cours ». */
    @Override
    protected void configurerAutrement(IdentifiantEtablissement etablissement) {
        essai.cycles().publier(etablissement, TACHE, new DefinitionDeCycleDeVie.Contenu("A_FAIRE",
                List.of(new EtatDuCycle("A_FAIRE", "À faire", "A_FAIRE"), new EtatDuCycle("FAITE", "Faite", "FAITE")),
                List.of(new TransitionDuCycle("TERMINER", "Terminer", "A_FAIRE", "FAITE", PERMISSION, false))),
                "admin.bsl");
    }

    @Override
    protected boolean porte(IdentifiantEtablissement etablissement, CycleDeModele cycle) {
        return essai.cycles().enVigueur(etablissement, cycle.objet()).contenu().equals(cycle.contenu());
    }

    @Override
    protected CycleDeModele invalide() {
        return new CycleDeModele(TACHE, new DefinitionDeCycleDeVie.Contenu("A_FAIRE",
                List.of(new EtatDuCycle("A_FAIRE", "À faire", "A_FAIRE"), new EtatDuCycle("FAITE", "Faite", "FAITE")),
                List.of(new TransitionDuCycle("TERMINER", "Terminer", "A_FAIRE", "FAITE", "inconnu.x.y", false))));
    }

    @Test
    @DisplayName("la capture prend la version en vigueur que le pilote a publiée")
    void captureLaVersionEnVigueur() {
        configurer(PILOTE);
        essai.cycles().publier(PILOTE, TACHE, CycleDeVieDesTaches.DECLARATION.parDefaut(), "admin");

        assertThat(volet.capturer(PILOTE)).containsExactly(
                new CycleDeModele(TACHE, CycleDeVieDesTaches.DECLARATION.parDefaut()));
    }

    @Test
    @DisplayName("aligner publie une version de plus dans la cible; les précédentes restent lisibles")
    void alignerPublie() {
        configurer(PILOTE);
        configurerAutrement(CIBLE);

        volet.appliquer(CIBLE, volet.capturer(PILOTE).getFirst(), new Application(true, "exploitation"));

        DefinitionDeCycleDeVie enVigueur = essai.cycles().enVigueur(CIBLE, TACHE);
        assertThat(enVigueur.version()).isEqualTo(3);
        assertThat(enVigueur.publiePar()).isEqualTo("exploitation");
        assertThat(essai.versions(CIBLE, TACHE)).hasSize(3);
    }

    @Test
    @DisplayName("un objet sans cycle de vie est refusé au rapport")
    void objetInconnu() {
        Ligne ligne = volet.appliquer(CIBLE, new CycleDeModele("visite", avecAttenteDuMedecin()),
                new Application(false, "exploitation"));

        assertThat(ligne.issue()).isEqualTo(Issue.REFUSE);
        assertThat(ligne.categorie()).isEqualTo("cycle de vie");
        assertThat(ligne.motif()).contains("visite");
    }
}
