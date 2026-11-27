package ca.vinaitsolution.telesoin.application.tenant;

import ca.vinaitsolution.telesoin.application.journal.EtablissementVise;
import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.tenant.ContactDEtablissement;
import ca.vinaitsolution.telesoin.domain.tenant.ContactsDeLEtablissement;
import ca.vinaitsolution.telesoin.domain.tenant.DepotContacts;
import ca.vinaitsolution.telesoin.domain.tenant.DepotEtablissements;
import ca.vinaitsolution.telesoin.domain.tenant.Etablissement;
import ca.vinaitsolution.telesoin.domain.tenant.EtatDuTenant;
import java.util.List;

/**
 * US-548 (DYN-SA-01, ADR-0148) — l'exploitation tient les contacts de l'organisme pour chaque établissement : à qui
 * écrire pour le contrat, un incident de sécurité, la fin du contrat.
 *
 * <p>Réservé à l'exploitation, comme tout le registre. La mise à jour est journalisée et versée au journal de
 * l'établissement visé (DYN-SA-09) : l'organisme voit que la plateforme a changé ses contacts. Un établissement
 * clôturé ne se met plus à jour — ses contacts sont ceux de ses archives, comme son nom.
 */
public class GererLesContacts {

    private final DepotEtablissements etablissements;
    private final DepotContacts depot;

    public GererLesContacts(DepotEtablissements etablissements, DepotContacts depot) {
        this.etablissements = etablissements;
        this.depot = depot;
    }

    /** @param telephone vide ou nul s'il n'est pas donné */
    public record SaisieContact(String fonction, String nom, String courriel, String telephone) {
    }

    /** @param auPlus nombre de contacts qu'un établissement peut déclarer */
    public record VueContacts(String code, List<SaisieContact> contacts, int auPlus) {

        public VueContacts {
            contacts = List.copyOf(contacts);
        }
    }

    public VueContacts consulter(ContexteAutorisation contexte, String code) {
        contexte.exigerUnDes(Role.ROLE_TS_SUPER_ADMIN);
        return versVue(depot.de(charger(code).identifiant()));
    }

    @Journalise(ActeJournalise.ADMINISTRER_UN_ETABLISSEMENT)
    public VueContacts definir(ContexteAutorisation contexte, @EtablissementVise String code,
                               List<SaisieContact> saisies) {
        contexte.exigerUnDes(Role.ROLE_TS_SUPER_ADMIN);
        Etablissement etablissement = charger(code);
        if (etablissement.etat() == EtatDuTenant.CLOTURE) {
            throw new RegleMetierViolee("refus.application.tenant.contacts-etablissement-cloture",
                    "Un établissement clôturé ne change plus de contacts : ce sont ceux de ses archives.");
        }
        ContactsDeLEtablissement contacts = new ContactsDeLEtablissement(etablissement.identifiant(),
                (saisies == null ? List.<SaisieContact>of() : saisies).stream()
                        .map(saisie -> new ContactDEtablissement(saisie.fonction(), saisie.nom(), saisie.courriel(),
                                saisie.telephone()))
                        .toList());
        depot.enregistrer(contacts);
        return versVue(contacts);
    }

    private Etablissement charger(String code) {
        return etablissements.parIdentifiant(new IdentifiantEtablissement(code))
                .orElseThrow(() -> new RessourceIntrouvable("refus.application.tenant.etablissement-introuvable",
                        "Aucun établissement inscrit sous le code « {{code}} ».", ParametreDeRefus.texte("code", code)));
    }

    private static VueContacts versVue(ContactsDeLEtablissement contacts) {
        return new VueContacts(contacts.etablissement().code(), contacts.contacts().stream()
                .map(contact -> new SaisieContact(contact.fonction(), contact.nom(), contact.courriel(),
                        contact.telephone()))
                .toList(), ContactsDeLEtablissement.AU_PLUS);
    }
}
