package ca.vinaitsolution.telesoin.application.communication.echanges;

import ca.vinaitsolution.telesoin.application.communication.echanges.AccesAuxEchanges.Lecteur;
import ca.vinaitsolution.telesoin.application.communication.echanges.VuesDesEchanges.VueAccesAppel;
import ca.vinaitsolution.telesoin.application.communication.echanges.VuesDesEchanges.VueAppelDeFil;
import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.domain.communication.EmetteurJetonMedia;
import ca.vinaitsolution.telesoin.domain.communication.echanges.AppelDeFil;
import ca.vinaitsolution.telesoin.domain.communication.echanges.Fil;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import java.time.Instant;
import java.util.List;
import java.util.function.BiConsumer;

/**
 * Appeler depuis un fil d'échanges, à deux ou en groupe (addenda 1, Q35; ADR-0182). Le jeton d'entrée dans la salle
 * n'est émis qu'après les règles du fil — participer, ne pas être archivé, être invité —, par le relais média existant;
 * il est court et ne vaut que pour cette salle. Aucun appel n'est enregistré.
 *
 * <p>Un appel qui n'est pas le sien est introuvable : on ne voit que les appels où l'on est invité.
 */
public class AppelerDansUnFil {

    private final SourcesDesEchanges sources;
    private final AccesAuxEchanges acces;
    private final EmetteurJetonMedia emetteur;

    public AppelerDansUnFil(SourcesDesEchanges sources, EmetteurJetonMedia emetteur) {
        this.sources = sources;
        this.acces = new AccesAuxEchanges(sources);
        this.emetteur = emetteur;
    }

    /** Lance l'appel du fil; s'il en vit déjà un, il se rejoint plutôt que de sonner deux fois. */
    @Journalise(ActeJournalise.APPELER_DANS_UN_FIL)
    public VueAccesAppel lancer(ContexteAutorisation contexte, String filVise, boolean avecVideo) {
        Lecteur lecteur = acces.exigerLAcces(contexte);
        Fil fil = acces.filLisible(contexte, lecteur, filVise);
        Instant maintenant = maintenant();
        if (vivant(contexte, fil, maintenant).isPresent()) {
            throw new RegleMetierViolee("refus.application.communication.echanges.appel-deja-en-cours",
                    "Un appel vit déjà dans ce fil : rejoignez-le.");
        }
        AppelDeFil appel = AppelDeFil.lancer(new AppelDeFil.Lancement(sources.temps().identifiants().get(),
                fil.identifiant(), contexte.etablissement(), lecteur.compte(), maintenant, avecVideo), fil);
        sources.depots().appels().enregistrer(appel);
        return acces(contexte, appel, lecteur, maintenant);
    }

    @Journalise(ActeJournalise.REPONDRE_A_UN_APPEL_DE_FIL)
    public VueAccesAppel rejoindre(ContexteAutorisation contexte, String filVise, String appelVise) {
        Lecteur lecteur = acces.exigerLAcces(contexte);
        Instant maintenant = maintenant();
        AppelDeFil appel = geste(contexte, lecteur, filVise, appelVise, (vise, compte) ->
                vise.rejoindre(compte, maintenant));
        return acces(contexte, appel, lecteur, maintenant);
    }

    @Journalise(ActeJournalise.REPONDRE_A_UN_APPEL_DE_FIL)
    public VueAppelDeFil quitter(ContexteAutorisation contexte, String filVise, String appelVise) {
        Lecteur lecteur = acces.exigerLAcces(contexte);
        Instant maintenant = maintenant();
        AppelDeFil appel = geste(contexte, lecteur, filVise, appelVise, (vise, compte) ->
                vise.quitter(compte, maintenant));
        return PresentationDesEchanges.appel(appel, lecteur.compte(), maintenant, acces.noms(contexte));
    }

    @Journalise(ActeJournalise.REPONDRE_A_UN_APPEL_DE_FIL)
    public VueAppelDeFil ignorer(ContexteAutorisation contexte, String filVise, String appelVise) {
        Lecteur lecteur = acces.exigerLAcces(contexte);
        Instant maintenant = maintenant();
        AppelDeFil appel = geste(contexte, lecteur, filVise, appelVise, (vise, compte) ->
                vise.ignorer(compte, maintenant));
        return PresentationDesEchanges.appel(appel, lecteur.compte(), maintenant, acces.noms(contexte));
    }

    /** Les appels qui sonnent pour la personne, dans tous ses fils; une sonnerie expirée est constatée au passage. */
    @Journalise(ActeJournalise.CONSULTER_LES_ECHANGES)
    public List<VueAppelDeFil> entrants(ContexteAutorisation contexte) {
        Lecteur lecteur = acces.exigerLAcces(contexte);
        Instant maintenant = maintenant();
        List<Fil> fils = acces.filsConnus(contexte, lecteur, maintenant).stream()
                .filter(fil -> fil.participeA(lecteur.compte(), maintenant)).toList();
        List<AppelDeFil> vivants = sources.depots().appels().appelsVivants(contexte,
                fils.stream().map(Fil::identifiant).toList());
        vivants.stream().filter(appel -> appel.expirerSi(maintenant)).forEach(sources.depots().appels()::enregistrer);
        AccesAuxEchanges.Noms noms = acces.noms(contexte);
        return vivants.stream().filter(appel -> appel.sonnePour(lecteur.compte(), maintenant))
                .map(appel -> PresentationDesEchanges.appel(appel, lecteur.compte(), maintenant, noms)).toList();
    }

    private java.util.Optional<AppelDeFil> vivant(ContexteAutorisation contexte, Fil fil, Instant maintenant) {
        List<AppelDeFil> vivants = sources.depots().appels().appelsVivants(contexte, List.of(fil.identifiant()));
        vivants.stream().filter(appel -> appel.expirerSi(maintenant)).forEach(sources.depots().appels()::enregistrer);
        return vivants.stream().filter(appel -> !appel.etat().estTerminal()).findFirst();
    }

    /** L'appel du fil où l'on participe encore et où l'on est invité; le geste, puis l'appel rangé. */
    private AppelDeFil geste(ContexteAutorisation contexte, Lecteur lecteur, String filVise, String appelVise,
                             BiConsumer<AppelDeFil, String> geste) {
        Fil fil = acces.filLisible(contexte, lecteur, filVise);
        AppelDeFil appel = sources.depots().appels().appel(contexte, AccesAuxEchanges.cle(appelVise, "appel"))
                .filter(trouve -> trouve.fil().equals(fil.identifiant()))
                .filter(trouve -> trouve.estInvite(lecteur.compte()))
                .filter(trouve -> fil.participeA(lecteur.compte(), maintenant()))
                .orElseThrow(() -> new RessourceIntrouvable(
                        "refus.application.communication.echanges.appel-introuvable",
                        "Appel introuvable dans ce fil : {{identifiant}}",
                        ParametreDeRefus.texte("identifiant", String.valueOf(appelVise))));
        try {
            geste.accept(appel, lecteur.compte());
        } finally {
            // Une sonnerie expirée constatée par le geste refusé reste constatée.
            sources.depots().appels().enregistrer(appel);
        }
        return appel;
    }

    private VueAccesAppel acces(ContexteAutorisation contexte, AppelDeFil appel, Lecteur lecteur, Instant maintenant) {
        return new VueAccesAppel(PresentationDesEchanges.appel(appel, lecteur.compte(), maintenant,
                acces.noms(contexte)), emetteur.emettrePourLaSalle(appel.nomDeSalle(), lecteur.compte(), true));
    }

    private Instant maintenant() {
        return sources.temps().horloge().instant();
    }
}
