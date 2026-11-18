package ca.vinaitsolution.telesoin.application.cyclevie;

import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.domain.cyclevie.DefinitionDeCycleDeVie;
import ca.vinaitsolution.telesoin.domain.cyclevie.ObjetACycleDeVie;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import java.util.List;

/**
 * Administration des cycles de vie par l'établissement (DYN-08) : consulter les versions d'un objet,
 * en publier une nouvelle. Il n'y a pas de brouillon côté serveur : l'écran compose la version
 * suivante à partir de la version en vigueur, et la publication la valide en entier.
 */
public class GererLesCyclesDeVie {

    private final CyclesDeVie cycles;
    private final PermissionsExigibles exigibles;

    public GererLesCyclesDeVie(CyclesDeVie cycles, PermissionsExigibles exigibles) {
        this.cycles = cycles;
        this.exigibles = exigibles;
    }

    /** Un objet, ce qu'il accepte, et ses versions — la plus récente d'abord. */
    public record VueObjet(String cle, List<String> natures, List<String> naturesTerminales, String natureInitiale,
                           List<DefinitionDeCycleDeVie> versions) {
    }

    public List<String> objets(ContexteAutorisation contexte) {
        contexte.exigerPermission("plateforme.cycles-de-vie.administrer", Role.ROLE_TS_ADMINISTRATION);
        return cycles.objets().stream().map(ObjetACycleDeVie::cle).toList();
    }

    public VueObjet consulter(ContexteAutorisation contexte, String objet) {
        contexte.exigerPermission("plateforme.cycles-de-vie.administrer", Role.ROLE_TS_ADMINISTRATION);
        ObjetACycleDeVie declaration = cycles.objet(objet);
        return new VueObjet(declaration.cle(), declaration.naturesTriees(),
                declaration.naturesTerminales().stream().sorted().toList(), declaration.natureInitiale(),
                cycles.versions(contexte.etablissement(), objet));
    }

    /**
     * Permissions qu'une transition peut exiger : celles qu'un rôle d'établissement peut porter.
     *
     * <p>Servies par l'écran des cycles de vie lui-même (DYN-09) : il les lisait dans
     * l'administration des rôles, si bien qu'une personne qui administre les cycles sans
     * administrer les rôles voyait son écran refusé à la première requête.
     */
    public List<String> permissionsExigibles(ContexteAutorisation contexte) {
        contexte.exigerPermission("plateforme.cycles-de-vie.administrer", Role.ROLE_TS_ADMINISTRATION);
        return List.copyOf(exigibles.lister());
    }

    @Journalise(ActeJournalise.PUBLIER_UN_CYCLE_DE_VIE)
    public DefinitionDeCycleDeVie publier(ContexteAutorisation contexte, String objet,
                                          DefinitionDeCycleDeVie.Contenu contenu) {
        contexte.exigerPermission("plateforme.cycles-de-vie.administrer", Role.ROLE_TS_ADMINISTRATION);
        return cycles.publier(contexte.etablissement(), objet, contenu, contexte.identifiantUtilisateur());
    }
}
