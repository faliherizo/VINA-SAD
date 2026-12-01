package ca.vinaitsolution.telesoin.domain.documentation;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.plateforme.CleDeModule;
import ca.vinaitsolution.telesoin.domain.plateforme.EcranDeNavigation;
import ca.vinaitsolution.telesoin.domain.plateforme.Surface;
import java.util.Collection;
import java.util.function.Predicate;

/**
 * Ce qu'une section du mode d'emploi documente : un écran précis, ou un module dans son ensemble
 * (FONC-S10, Contrat 0.01.08).
 *
 * <p>Le rattachement décide de qui lit la section. Une section d'écran n'est servie qu'à qui peut
 * ouvrir cet écran — rôle et module actif, la règle même du menu ; une section de module, à tout
 * établissement où le module est offert. Décrire un écran qu'on ne peut pas ouvrir ferait chercher
 * une fonction absente, et conclure à une panne.
 *
 * @param module  module qui fournit ce qui est documenté
 * @param surface surface de l'écran; vide pour une section de module
 * @param ecran   chemin web ou clé d'onglet mobile; vide pour une section de module
 */
public record RattachementDAide(CleDeModule module, Surface surface, String ecran) {

    public RattachementDAide {
        if (module == null) {
            throw new RegleMetierViolee("refus.domaine.documentation.section-aide-appartient-module",
                    "Une section d'aide appartient à un module.");
        }
        if ((surface == null) != (ecran == null)) {
            throw new RegleMetierViolee("refus.domaine.documentation.ecran-documente-porte-fois-surface-chemin",
                    "Un écran documenté porte à la fois sa surface et son chemin.");
        }
        if (ecran != null && ecran.isBlank()) {
            throw new RegleMetierViolee("refus.domaine.documentation.chemin-ecran-documente-obligatoire",
                    "Le chemin d'un écran documenté est obligatoire.");
        }
    }

    public static RattachementDAide auModule(CleDeModule module) {
        return new RattachementDAide(module, null, null);
    }

    public static RattachementDAide aLEcran(CleDeModule module, Surface surface, String ecran) {
        return new RattachementDAide(module, surface, ecran);
    }

    public boolean porteSurUnEcran() {
        return ecran != null;
    }

    /** La section documente-t-elle cet écran du plan de navigation ? */
    public boolean designe(EcranDeNavigation candidat) {
        return candidat.surface() == surface && candidat.chemin().equals(ecran);
    }

    /**
     * La section est-elle servie à une personne ?
     *
     * @param moduleOffert vrai pour un module actif ce jour-là dans l'établissement
     * @param ouverts      écrans que la personne peut ouvrir (rôle et module actif)
     */
    public boolean estServi(Predicate<CleDeModule> moduleOffert,
                            Collection<EcranDeNavigation> ouverts) {
        if (!porteSurUnEcran()) {
            return moduleOffert.test(module);
        }
        return ouverts.stream().anyMatch(this::designe);
    }
}
