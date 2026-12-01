package ca.vinaitsolution.telesoin.application.organisation;

import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.organisation.DepotOrganisation;
import ca.vinaitsolution.telesoin.domain.organisation.DepotPortsDAttache;
import ca.vinaitsolution.telesoin.domain.organisation.Equipe;
import ca.vinaitsolution.telesoin.domain.organisation.PointDeService;
import ca.vinaitsolution.telesoin.domain.organisation.PortDAttache;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeSet;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Rattachement des intervenants : leurs équipes, et leur port d'attache (critère 1.3 du Devis).
 *
 * <p>L'appartenance aux équipes se règle toujours à l'écran d'organisation; ici on la lit, à côté du
 * port d'attache, pour voir d'un coup d'œil qui relève de quel territoire. Un intervenant sans port
 * d'attache n'est pas en défaut : il n'est simplement compté dans la capacité d'aucune unité.
 */
public class RattacherLesIntervenants {

    private final DepotOrganisation organisation;
    private final DepotPortsDAttache ports;

    public RattacherLesIntervenants(DepotOrganisation organisation, DepotPortsDAttache ports) {
        this.organisation = organisation;
        this.ports = ports;
    }

    /** L'unité d'attache telle qu'on la montre; {@code active} à faux si elle a été désactivée depuis. */
    public record VueUnite(String code, String libelle, String codeTerritoire, boolean active) {
    }

    /** Un intervenant, ses équipes actives et son port d'attache s'il en a un. */
    public record VueIntervenant(String identifiant, List<String> equipes, VueUnite portDAttache) {
    }

    /** Les membres des équipes et les intervenants rattachés, par identifiant. */
    public List<VueIntervenant> lister(ContexteAutorisation contexte) {
        exigerLaGestion(contexte);
        List<Equipe> equipes = organisation.equipes(contexte, null).stream().filter(Equipe::estActive).toList();
        Map<String, PortDAttache> attaches = ports.tous(contexte).stream()
                .collect(Collectors.toMap(PortDAttache::intervenant, Function.identity()));
        Map<String, PointDeService> unites = organisation.pointsDeService(contexte, null).stream()
                .collect(Collectors.toMap(PointDeService::code, Function.identity()));
        TreeSet<String> intervenants = new TreeSet<>(attaches.keySet());
        equipes.forEach(equipe -> intervenants.addAll(equipe.membres()));
        List<VueIntervenant> vues = new ArrayList<>();
        for (String intervenant : intervenants) {
            vues.add(new VueIntervenant(intervenant, equipes.stream().filter(equipe -> equipe.compte(intervenant))
                    .map(Equipe::libelle).sorted().toList(),
                    Optional.ofNullable(attaches.get(intervenant)).map(port -> unites.get(port.codeUnite()))
                            .map(RattacherLesIntervenants::vue).orElse(null)));
        }
        return vues;
    }

    /**
     * Fixe le port d'attache d'un intervenant, ou le retire si aucune unité n'est donnée. Une unité
     * choisie de neuf doit être active; garder celle qu'il a déjà ne réécrit rien.
     */
    @Journalise(ActeJournalise.RATTACHER_UN_INTERVENANT)
    public void fixerLePortDAttache(ContexteAutorisation contexte, String intervenant, String codeUnite) {
        exigerLaGestion(contexte);
        if (codeUnite == null || codeUnite.isBlank()) {
            ports.retirer(contexte, intervenant);
            return;
        }
        PortDAttache port = new PortDAttache(contexte.etablissement(), intervenant, codeUnite);
        PointDeService unite = organisation.pointDeService(contexte, port.codeUnite())
                .orElseThrow(() -> new RegleMetierViolee("refus.application.organisation.unite-existe",
                        "L'unité « {{codeUnite}} » n'existe pas.",
                        ParametreDeRefus.texte("codeUnite", String.valueOf(codeUnite))));
        boolean inchange = ports.de(contexte, port.intervenant()).filter(port::equals).isPresent();
        if (!unite.actif() && !inchange) {
            throw new RegleMetierViolee("refus.application.organisation.unite-desactivee-recoit-plus-nouveaux-intervenants",
                    "L'unité « {{unite}} » est désactivée : elle ne reçoit plus de nouveaux intervenants.",
                    ParametreDeRefus.texte("unite", String.valueOf(unite.libelle())));
        }
        ports.enregistrer(port);
    }

    private static VueUnite vue(PointDeService unite) {
        return new VueUnite(unite.code(), unite.libelle(), unite.codeTerritoire(), unite.actif());
    }

    private static void exigerLaGestion(ContexteAutorisation contexte) {
        contexte.exigerPermission("organisation.rattachements.gerer",
                Role.ROLE_TS_PILOTAGE, Role.ROLE_TS_ADMINISTRATION);
    }
}
