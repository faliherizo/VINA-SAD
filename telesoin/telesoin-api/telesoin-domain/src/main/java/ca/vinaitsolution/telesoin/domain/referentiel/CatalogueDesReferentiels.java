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
                    .orElseThrow(() -> new ReferentielInvalide("Le type « %s » appartient au module inconnu « %s »."
                            .formatted(type.cle(), type.module().valeur())));
            if (!module.referentiels().contains(type.cle())) {
                throw new ReferentielInvalide("Le module « %s » n'annonce pas le type « %s »."
                        .formatted(module.cle().valeur(), type.cle()));
            }
            if (type.parent().isPresent() && !types.containsKey(type.typeParent())) {
                throw new ReferentielInvalide("Le type parent « %s » de « %s » doit être déclaré avant lui."
                        .formatted(type.typeParent(), type.cle()));
            }
            if (types.put(type.cle(), type) != null) {
                throw new ReferentielInvalide("Le type « %s » est déclaré deux fois.".formatted(type.cle()));
            }
            verifierLaSemenceDuParent(type, types);
        }
        for (DescripteurDeModule module : modules.modules()) {
            for (String annonce : module.referentiels()) {
                if (!types.containsKey(annonce)) {
                    throw new ReferentielInvalide("Le module « %s » annonce « %s » sans le définir."
                            .formatted(module.cle().valeur(), annonce));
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
                throw new ReferentielInvalide("La semence « %s » de « %s » relève d'un parent inconnu « %s »."
                        .formatted(semence.code(), type.cle(), semence.codeParent()));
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
