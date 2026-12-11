package ca.vinaitsolution.telesoin.application.rapport;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.plateforme.ModuleInactif;
import ca.vinaitsolution.telesoin.domain.plateforme.OffreDesFonctionnalites;
import ca.vinaitsolution.telesoin.domain.rapport.TypeRapport;

/**
 * Un rapport est-il offert à l'établissement du contexte (ADR-0166, US-567, ADR-0167)? Son module facultatif doit
 * l'être, et l'exploitation ne doit pas l'avoir retiré. Un seul endroit, pour que le détail d'un rapport (US-618) ne
 * s'ouvre jamais là où le rapport lui-même est fermé.
 */
public record OffreDesRapports(ModulesOfferts modules, OffreDesFonctionnalites fonctionnalites) {

    public boolean estOffert(ContexteAutorisation contexte, TypeRapport type) {
        return type.moduleRequis().map(module -> modules.estOffert(contexte, module)).orElse(true)
                && fonctionnalites.estOfferte(contexte, type.fonctionnalite());
    }

    /**
     * @throws ModuleInactif                                                         si le module du rapport ne l'est pas
     * @throws ca.vinaitsolution.telesoin.domain.plateforme.FonctionnaliteNonOfferte si le rapport est retiré
     */
    public void exigerOffert(ContexteAutorisation contexte, TypeRapport type) {
        type.moduleRequis().filter(module -> !modules.estOffert(contexte, module)).ifPresent(module -> {
            throw new ModuleInactif(module);
        });
        fonctionnalites.exigerOfferte(contexte, type.fonctionnalite());
    }
}
