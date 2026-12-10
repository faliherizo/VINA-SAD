package ca.vinaitsolution.telesoin.domain.referentiel;

import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.plateforme.CatalogueDesModules;
import ca.vinaitsolution.telesoin.domain.plateforme.CleDeModule;
import ca.vinaitsolution.telesoin.domain.plateforme.DescripteurDeModule;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;

/**
 * Types de référentiels de la version déployée (US-201), constitués au démarrage.
 *
 * <p>Ce que chaque module déclare au catalogue (« je fournis {@code sexe} ») et ce qu'il définit ici
 * doivent coïncider : un type annoncé sans définition, ou défini sans être annoncé, empêche le
 * démarrage. Un type dépendant ne peut relever que d'un type déclaré avant lui, ce qui exclut les
 * cycles et donne l'ordre dans lequel semer.
 */
public final class CatalogueDesReferentiels {

    private final Map<String, TypeDeReferentiel> types;

    private CatalogueDesReferentiels(Map<String, TypeDeReferentiel> types) {
        this.types = types;
    }

    public static CatalogueDesReferentiels constituer(CatalogueDesModules modules,
                                                      Collection<TypeDeReferentiel> declares) {
        Map<String, TypeDeReferentiel> types = new LinkedHashMap<>();
        for (TypeDeReferentiel type : declares) {
            DescripteurDeModule module = modules.modules().stream()
                    .filter(descripteur -> descripteur.cle().equals(type.module()))
                    .findFirst()
                    .orElseThrow(() -> new ReferentielInvalide("refus.domaine.referentiel.type-appartient-module-inconnu",
                            "Le type « {{cle}} » appartient au module inconnu « {{valeur}} ».",
                            ParametreDeRefus.texte("cle", String.valueOf(type.cle())),
                            ParametreDeRefus.texte("valeur", String.valueOf(type.module().valeur()))));
            if (!module.referentiels().contains(type.cle())) {
                throw new ReferentielInvalide("refus.domaine.referentiel.module-annonce-type",
                        "Le module « {{valeur}} » n'annonce pas le type « {{cle}} ».",
                        ParametreDeRefus.texte("valeur", String.valueOf(module.cle().valeur())),
                        ParametreDeRefus.texte("cle", String.valueOf(type.cle())));
            }
            if (type.parent().isPresent() && !types.containsKey(type.typeParent())) {
                throw new ReferentielInvalide("refus.domaine.referentiel.type-parent-declare-avant",
                        "Le type parent « {{typeParent}} » de « {{cle}} » doit être déclaré avant lui.",
                        ParametreDeRefus.texte("typeParent", String.valueOf(type.typeParent())),
                        ParametreDeRefus.texte("cle", String.valueOf(type.cle())));
            }
            if (types.put(type.cle(), type) != null) {
                throw new ReferentielInvalide("refus.domaine.referentiel.type-declare-deux-fois",
                        "Le type « {{cle}} » est déclaré deux fois.",
                        ParametreDeRefus.texte("cle", String.valueOf(type.cle())));
            }
            verifierLaSemenceDuParent(type, types);
        }
        for (DescripteurDeModule module : modules.modules()) {
            for (String annonce : module.referentiels()) {
                if (!types.containsKey(annonce)) {
                    throw new ReferentielInvalide("refus.domaine.referentiel.module-annonce-sans-definir",
                            "Le module « {{valeur}} » annonce « {{annonce}} » sans le définir.",
                            ParametreDeRefus.texte("valeur", String.valueOf(module.cle().valeur())),
                            ParametreDeRefus.texte("annonce", String.valueOf(annonce)));
                }
            }
        }
        return new CatalogueDesReferentiels(types);
    }

    private static void verifierLaSemenceDuParent(TypeDeReferentiel type, Map<String, TypeDeReferentiel> types) {
        type.parent().ifPresent(parent -> type.semence().forEach(semence -> {
            boolean existe = types.get(parent).semence().stream()
                    .anyMatch(candidate -> candidate.code().equals(semence.codeParent()));
            if (!existe) {
                throw new ReferentielInvalide("refus.domaine.referentiel.semence-releve-parent-inconnu",
                        "La semence « {{code}} » de « {{cle}} » relève d'un parent inconnu « {{codeParent}} ».",
                        ParametreDeRefus.texte("code", String.valueOf(semence.code())),
                        ParametreDeRefus.texte("cle", String.valueOf(type.cle())),
                        ParametreDeRefus.texte("codeParent", String.valueOf(semence.codeParent())));
            }
        }));
    }

    public TypeDeReferentiel type(String cle) {
        TypeDeReferentiel type = types.get(cle);
        if (type == null) {
            throw new RessourceIntrouvable("refus.domaine.referentiel.aucun-referentiel",
                    "Aucun référentiel « {{cle}} ».",
                    ParametreDeRefus.texte("cle", String.valueOf(cle)));
        }
        return type;
    }

    /** Types des modules offerts, dans l'ordre de déclaration — parents d'abord. */
    public List<TypeDeReferentiel> types(Predicate<CleDeModule> moduleOffert) {
        return types.values().stream().filter(type -> moduleOffert.test(type.module())).toList();
    }
}
