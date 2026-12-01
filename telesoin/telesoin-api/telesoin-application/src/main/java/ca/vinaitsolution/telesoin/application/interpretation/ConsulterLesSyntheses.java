package ca.vinaitsolution.telesoin.application.interpretation;

import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.application.suivi.PorteeDuDossier;
import ca.vinaitsolution.telesoin.domain.consentement.AccesAuDossier;
import ca.vinaitsolution.telesoin.domain.interpretation.DepotSyntheses;
import ca.vinaitsolution.telesoin.domain.interpretation.NiveauDePreoccupation;
import ca.vinaitsolution.telesoin.domain.interpretation.Observation;
import ca.vinaitsolution.telesoin.domain.interpretation.PisteClinique;
import ca.vinaitsolution.telesoin.domain.interpretation.Recommandation;
import ca.vinaitsolution.telesoin.domain.interpretation.SyntheseClinique;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Lecture des synthèses d'aide à l'interprétation, sous deux formes qui ne se confondent pas.
 *
 * <p>Aux <strong>personnes soignantes</strong> — infirmière, médecin, pilote clinique — la synthèse
 * entière : résumé, observations avec leurs appuis, pistes avec leurs éléments à vérifier, suites
 * proposées, signature du rédacteur et état de la revue. C'est le <em>rapport de santé</em> que
 * demande la section 10.3, et il est fait pour être contesté autant que suivi.
 *
 * <p>À l'<strong>usager</strong>, dans son espace et sur son téléphone, l'extrait que le domaine
 * autorise : seulement après revue, et sans les pistes cliniques
 * ({@link SyntheseClinique#extraitPourLUsager()}).
 *
 * <p><strong>Portée</strong> (FONC-T01). À portée d'équipe, une synthèse ne se lit que si une
 * équipe active de la personne suit l'usager, et la file d'interprétation ne compte que celles-là
 * — bornée en base, pour qu'une file de dix ne s'arrête pas à deux quand d'autres attendent.
 */
public class ConsulterLesSyntheses {

    private static final int LIMITE_PAR_DEFAUT = 10;
    private static final String CONSULTER = "telesurveillance.interpretations.consulter";

    private final DepotSyntheses depotSyntheses;
    private final PorteeDuDossier portee;
    private final Clock horloge;

    public ConsulterLesSyntheses(DepotSyntheses depotSyntheses, PorteeDuDossier portee, Clock horloge) {
        this.depotSyntheses = depotSyntheses;
        this.portee = portee;
        this.horloge = horloge;
    }

    public record VueObservation(String sujet, String constat, String appui) {
    }

    public record VuePiste(String intitule, String raisonnement, String certitude,
                           List<String> elementsAVerifier) {
    }

    public record VueRecommandation(String libelle, long delaiEnHeures, String justification) {
    }

    public record VueRevue(String auteur, String statut, String commentaire, Instant faiteA) {
    }

    /** Synthèse complète, destinée aux personnes soignantes. */
    public record VueSynthese(String identifiant, String usager, String declencheur, Instant redigeeA,
                              Instant fenetreDebut, Instant fenetreFin, int sourcesLues,
                              String niveau, String niveauLibelle, String resume,
                              List<VueObservation> observations, List<VuePiste> pistes,
                              List<VueRecommandation> recommandations, String signature,
                              String etat, boolean statuee, boolean opposable, boolean perimee,
                              VueRevue revue) {
    }

    /** Extrait relu, destiné à l'usager lui-même. */
    /**
     * Ce que l'usagère lit de sa propre lecture.
     *
     * <p>Sans les observations : elles citent les valeurs et le seuil appliqué, à l'usage d'une
     * personne soignante qui doit pouvoir contredire la machine. Le résumé, lui, est celui qui lui
     * est destiné — écrit dans ses mots, non dans ceux de l'équipe.
     */
    public record VueExtrait(String identifiant, Instant redigeeA, String niveau,
                             String niveauLibelle, String resume,
                             List<VueRecommandation> recommandations, String reluPar,
                             String commentaireDuRelecteur) {
    }

    /**
     * Les synthèses entières d'un usager — le panneau de son dossier de santé.
     *
     * <p>Exige la consultation des interprétations en plus du titre d'accès, comme
     * {@link #parIdentifiant} : l'usager et le proche consenti ne lisent que l'extrait relu
     * ({@link #pourLUsager}). C'est ce qui ouvre l'adresse à un rôle personnalisé sans l'ouvrir à eux.
     */
    @Journalise(ActeJournalise.CONSULTER_LES_SYNTHESES)
    public List<VueSynthese> deLUsager(ContexteAutorisation contexte, IdentifiantUsager usager,
                                       Integer limite) {
        contexte.exigerPermission("telesurveillance.interpretations.consulter", Role.ROLE_TS_INTERVENANT, Role.ROLE_TS_PILOTAGE);
        exigerLaLecture(contexte, usager);
        Instant maintenant = horloge.instant();
        return depotSyntheses.parUsager(contexte, usager, borner(limite)).stream()
                .map(synthese -> versVue(synthese, maintenant))
                .toList();
    }

    /**
     * Une synthèse entière, par son identifiant — la lecture de l'écran des interprétations.
     *
     * <p>Exige la consultation des interprétations en plus du titre d'accès au dossier (DYN-09) :
     * ce titre admet l'usager lui-même et le proche consenti, à qui seul l'extrait relu est destiné
     * ({@link #pourLUsager}). La porte du transport les tenait à l'écart de cette adresse; la
     * permission le fait désormais ici, ce qui permet à la porte de ne plus filtrer par rôle codé.
     */
    @Journalise(ActeJournalise.CONSULTER_LES_SYNTHESES)
    public VueSynthese parIdentifiant(ContexteAutorisation contexte, UUID identifiant) {
        contexte.exigerPermission("telesurveillance.interpretations.consulter", Role.ROLE_TS_INTERVENANT, Role.ROLE_TS_PILOTAGE);
        SyntheseClinique synthese = depotSyntheses.parIdentifiant(contexte, identifiant)
                .orElseThrow(() -> new RessourceIntrouvable("refus.application.interpretation.synthese-introuvable",
                        "Synthèse introuvable."));
        exigerLaLecture(contexte, synthese.usager());
        contexte.exigerMemeEtablissement(synthese.etablissement());
        return versVue(synthese, horloge.instant());
    }

    /**
     * File des lectures que personne n'a encore relues.
     *
     * <p>C'est ce qui empêche l'aide à l'interprétation de devenir une pile de textes non lus : une
     * synthèse produite et jamais relue n'a servi à rien, et le savoir est la condition pour retirer
     * la fonction si elle n'apporte pas.
     */
    @Journalise(ActeJournalise.CONSULTER_LES_SYNTHESES)
    public List<VueSynthese> enAttenteDeRevue(ContexteAutorisation contexte, Integer limite) {
        contexte.exigerPermission("telesurveillance.interpretations.consulter", Role.ROLE_TS_INTERVENANT, Role.ROLE_TS_PILOTAGE);
        Instant maintenant = horloge.instant();
        return depotSyntheses.enAttenteDeRevue(contexte, portee.de(contexte, CONSULTER), borner(limite)).stream()
                .map(synthese -> versVue(synthese, maintenant))
                .toList();
    }

    /** Extraits relus du dossier de l'usager courant — son espace, et l'application mobile. */
    @Journalise(ActeJournalise.CONSULTER_LES_SYNTHESES)
    public List<VueExtrait> pourLUsager(ContexteAutorisation contexte, IdentifiantUsager usager,
                                        Integer limite) {
        exigerLaLecture(contexte, usager);
        return depotSyntheses.parUsager(contexte, usager, borner(limite)).stream()
                .flatMap(synthese -> synthese.extraitPourLUsager().stream())
                .map(this::versVue)
                .toList();
    }

    private void exigerLaLecture(ContexteAutorisation contexte, IdentifiantUsager usager) {
        portee.exigerLAcces(contexte, usager, AccesAuDossier.Action.LIRE_UNE_SYNTHESE);
    }

    private int borner(Integer limite) {
        if (limite == null || limite <= 0) {
            return LIMITE_PAR_DEFAUT;
        }
        return Math.min(limite, 50);
    }

    private VueSynthese versVue(SyntheseClinique synthese, Instant maintenant) {
        return new VueSynthese(
                synthese.identifiant().toString(),
                synthese.usager().toString(),
                synthese.declencheur().libelle(),
                synthese.redigeeA(),
                synthese.fenetreDebut(),
                synthese.fenetreFin(),
                synthese.sourcesLues(),
                synthese.niveau().name(),
                synthese.niveau().libelle(),
                synthese.resume(),
                synthese.observations().stream().map(this::versVue).toList(),
                synthese.pistes().stream().map(this::versVue).toList(),
                synthese.recommandations().stream().map(this::versVue).toList(),
                synthese.signature(),
                synthese.etatLisible(),
                synthese.estStatuee(),
                synthese.estOpposable(),
                synthese.estPerimee(maintenant),
                synthese.revueEventuelle()
                        .map(revue -> new VueRevue(revue.auteur(), revue.statut().name(),
                                revue.commentaire(), revue.faiteA()))
                        .orElse(null));
    }

    private VueExtrait versVue(SyntheseClinique.ExtraitPourUsager extrait) {
        return new VueExtrait(extrait.identifiant().toString(), extrait.redigeeA(),
                extrait.niveau().name(), libelle(extrait.niveau()), extrait.resume(),
                extrait.recommandations().stream().map(this::versVue).toList(),
                extrait.reluPar(), extrait.commentaireDuRelecteur());
    }

    private String libelle(NiveauDePreoccupation niveau) {
        return niveau.libelle();
    }

    private VueObservation versVue(Observation observation) {
        return new VueObservation(observation.sujet(), observation.constat(), observation.appui());
    }

    private VuePiste versVue(PisteClinique piste) {
        return new VuePiste(piste.intitule(), piste.raisonnement(), piste.certitude().libelle(),
                piste.elementsAVerifier());
    }

    private VueRecommandation versVue(Recommandation recommandation) {
        return new VueRecommandation(recommandation.libelle(), recommandation.delaiEnHeures(),
                recommandation.justification());
    }
}
