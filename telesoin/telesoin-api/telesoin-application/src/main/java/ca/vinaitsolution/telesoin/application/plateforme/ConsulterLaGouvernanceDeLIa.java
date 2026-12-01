package ca.vinaitsolution.telesoin.application.plateforme;

import ca.vinaitsolution.telesoin.domain.libelle.LangueDeLibelle;
import ca.vinaitsolution.telesoin.domain.partage.CalendrierDesEtablissements;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.plateforme.DepotModulesDuTenant;
import ca.vinaitsolution.telesoin.domain.plateforme.ModulesDuTenant;
import ca.vinaitsolution.telesoin.domain.tenant.DepotEtablissements;
import java.time.LocalDate;
import java.util.List;

/**
 * FONC-S13 (Contrat 10.26) — l'état de la gouvernance de l'IA d'un établissement : sa situation, son
 * registre d'autorisations avec l'historique des décisions, et le registre des usages.
 *
 * <p>Deux lecteurs : l'exploitation, qui tient le registre de chaque établissement, et
 * l'administration de l'établissement, qui doit pouvoir constater ce qui a été autorisé en son nom.
 * Une autorisation « valide jusqu'au 31 décembre » l'est jusqu'à minuit à l'heure de l'établissement
 * (DYN-05), pour l'un comme pour l'autre.
 */
public class ConsulterLaGouvernanceDeLIa {

    private final DepotEtablissements etablissements;
    private final DepotModulesDuTenant modules;
    private final PerimetreDeLIa perimetre;
    private final CalendrierDesEtablissements calendrier;

    public ConsulterLaGouvernanceDeLIa(DepotEtablissements etablissements, DepotModulesDuTenant modules,
                                       PerimetreDeLIa perimetre, CalendrierDesEtablissements calendrier) {
        this.etablissements = etablissements;
        this.modules = modules;
        this.perimetre = perimetre;
        this.calendrier = calendrier;
    }

    /**
     * @param situation    voir {@link ca.vinaitsolution.telesoin.domain.plateforme.SituationDeLIa}
     * @param autorisations de la plus récemment inscrite à la plus ancienne
     * @param usages        les systèmes, avec le moteur que l'établissement a retenu et leur fiche (Devis 21.2)
     */
    public record VueGouvernanceIa(String etablissement, String situation, List<VueAutorisationIa> autorisations,
                                   List<PerimetreDeLIa.VueSystemeDIa> usages) {
    }

    public VueGouvernanceIa pourLExploitation(ContexteAutorisation contexte, String code) {
        return pourLExploitation(contexte, code, LangueDeLibelle.FRANCAIS);
    }

    /** Le registre d'un établissement, les systèmes décrits dans la langue de l'écran (ADR-0122). */
    public VueGouvernanceIa pourLExploitation(ContexteAutorisation contexte, String code, LangueDeLibelle langue) {
        contexte.exigerUnDes(Role.ROLE_TS_SUPER_ADMIN);
        IdentifiantEtablissement etablissement = new IdentifiantEtablissement(code);
        if (etablissements.parIdentifiant(etablissement).isEmpty()) {
            throw new RessourceIntrouvable("refus.application.plateforme.aucun-etablissement-inscrit-sous-code",
                    "Aucun établissement inscrit sous le code « {{code}} ».",
                    ParametreDeRefus.texte("code", String.valueOf(code)));
        }
        return vue(etablissement, langue);
    }

    /** Le registre de l'établissement, les systèmes décrits en français : celui que l'inventaire exporte. */
    public VueGouvernanceIa pourLEtablissement(ContexteAutorisation contexte) {
        return pourLEtablissement(contexte, LangueDeLibelle.FRANCAIS);
    }

    /** Le même registre, les systèmes décrits dans la langue de l'écran (ADR-0122). */
    public VueGouvernanceIa pourLEtablissement(ContexteAutorisation contexte, LangueDeLibelle langue) {
        contexte.exigerPermission("plateforme.gouvernance-ia.consulter", Role.ROLE_TS_ADMINISTRATION);
        return vue(contexte.etablissement(), langue);
    }

    private VueGouvernanceIa vue(IdentifiantEtablissement etablissement, LangueDeLibelle langue) {
        LocalDate aujourdHui = calendrier.aujourdHui(etablissement);
        ModulesDuTenant etat = modules.de(etablissement);
        return new VueGouvernanceIa(etablissement.code(), perimetre.situation(etat, aujourdHui).name(),
                etat.autorisations().autorisations().stream()
                        .map(autorisation -> VueAutorisationIa.de(autorisation, aujourdHui)).toList(),
                perimetre.usagesPour(etablissement, langue));
    }
}
