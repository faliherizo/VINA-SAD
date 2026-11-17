package ca.vinaitsolution.telesoin.application.plateforme;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.plateforme.DepotModulesDuTenant;
import ca.vinaitsolution.telesoin.domain.plateforme.ModulesDuTenant;
import ca.vinaitsolution.telesoin.domain.tenant.DepotEtablissements;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;

/**
 * FONC-S13 (Contrat 10.26) — l'état de la gouvernance de l'IA d'un établissement : sa situation, son
 * registre d'autorisations avec l'historique des décisions, et le registre des usages.
 *
 * <p>Deux lecteurs : l'exploitation, qui tient le registre de chaque établissement, et
 * l'administration de l'établissement, qui doit pouvoir constater ce qui a été autorisé en son nom.
 */
public class ConsulterLaGouvernanceDeLIa {

    private final DepotEtablissements etablissements;
    private final DepotModulesDuTenant modules;
    private final PerimetreDeLIa perimetre;
    private final Clock horloge;

    public ConsulterLaGouvernanceDeLIa(DepotEtablissements etablissements, DepotModulesDuTenant modules,
                                       PerimetreDeLIa perimetre, Clock horloge) {
        this.etablissements = etablissements;
        this.modules = modules;
        this.perimetre = perimetre;
        this.horloge = horloge;
    }

    /**
     * @param situation    voir {@link ca.vinaitsolution.telesoin.domain.plateforme.SituationDeLIa}
     * @param autorisations de la plus récemment inscrite à la plus ancienne
     */
    public record VueGouvernanceIa(String etablissement, String situation, List<VueAutorisationIa> autorisations,
                                   List<PerimetreDeLIa.VueSystemeDIa> usages) {
    }

    public VueGouvernanceIa pourLExploitation(ContexteAutorisation contexte, String code) {
        contexte.exigerUnDes(Role.ROLE_TS_SUPER_ADMIN);
        IdentifiantEtablissement etablissement = new IdentifiantEtablissement(code);
        if (etablissements.parIdentifiant(etablissement).isEmpty()) {
            throw new RessourceIntrouvable("Aucun établissement inscrit sous le code « %s ».".formatted(code));
        }
        return vue(etablissement);
    }

    public VueGouvernanceIa pourLEtablissement(ContexteAutorisation contexte) {
        contexte.exigerPermission("plateforme.gouvernance-ia.consulter", Role.ROLE_TS_ADMINISTRATION);
        return vue(contexte.etablissement());
    }

    private VueGouvernanceIa vue(IdentifiantEtablissement etablissement) {
        LocalDate aujourdHui = LocalDate.now(horloge);
        ModulesDuTenant etat = modules.de(etablissement);
        return new VueGouvernanceIa(etablissement.code(), perimetre.situation(etat, aujourdHui).name(),
                etat.autorisations().autorisations().stream()
                        .map(autorisation -> VueAutorisationIa.de(autorisation, aujourdHui)).toList(),
                perimetre.usages());
    }
}
