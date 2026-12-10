package ca.vinaitsolution.telesoin.domain.plateforme;

import ca.vinaitsolution.telesoin.domain.partage.MotifDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;

/**
 * RG-104-4 — la fonction appartient à un module que le tenant n'a pas (ou plus).
 *
 * <p>« Introuvable » plutôt que « refusé » : pour l'établissement, la fonction n'existe pas. Ses
 * données, elles, restent intactes et reviennent à la réactivation.
 */
public class ModuleInactif extends RessourceIntrouvable {

    /** Clé stable de l'erreur, pour que l'interface l'explique sans analyser le message. */
    public static final String CODE = "erreur.module-indisponible";

    private final transient CleDeModule module;

    public ModuleInactif(CleDeModule module) {
        super("refus.domaine.plateforme.module-inactif",
                "Cette fonction relève du module « {{module}} », qui n'est pas offert à votre établissement.",
                ParametreDeRefus.texte("module", String.valueOf(module)));
        this.module = module;
    }

    /** Pour une fonction plus fine que le module : une fonctionnalité retirée (ADR-0167). */
    protected ModuleInactif(CleDeModule module, MotifDeRefus motif) {
        super(motif);
        this.module = module;
    }

    public CleDeModule module() {
        return module;
    }
}
