package ca.vinaitsolution.telesoin.application.cyclevie;

import ca.vinaitsolution.telesoin.domain.cyclevie.CycleDeVieInvalide;
import ca.vinaitsolution.telesoin.domain.cyclevie.DefinitionDeCycleDeVie;
import ca.vinaitsolution.telesoin.domain.cyclevie.DepotCyclesDeVie;
import ca.vinaitsolution.telesoin.domain.cyclevie.ObjetACycleDeVie;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.plateforme.CatalogueDesModules;
import ca.vinaitsolution.telesoin.domain.plateforme.DescripteurDeModule;
import java.time.Clock;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Cycles de vie en vigueur, pour les cas d'utilisation qui les appliquent (DYN-08).
 *
 * <p>Un établissement qui n'a rien configuré reçoit, à la première lecture, le cycle par défaut de
 * l'objet publié en version 1 — le cycle que le code imposait jusque-là. Publier plutôt que servir
 * un défaut volatil : une instance doit pouvoir retenir une version qui existe, et la relire.
 */
public class CyclesDeVie {

    static final String AUTEUR_DU_DEFAUT = "plateforme";

    private final Map<String, ObjetACycleDeVie> objets;
    private final DepotCyclesDeVie depot;
    private final Set<String> permissionsDeclarees;
    private final Clock horloge;

    public CyclesDeVie(List<ObjetACycleDeVie> objets, DepotCyclesDeVie depot, CatalogueDesModules modules,
                       Clock horloge) {
        this.objets = objets.stream().collect(Collectors.toUnmodifiableMap(ObjetACycleDeVie::cle, Function.identity()));
        this.depot = depot;
        this.permissionsDeclarees = modules.modules().stream()
                .map(DescripteurDeModule::permissions).flatMap(Set::stream).collect(Collectors.toUnmodifiableSet());
        this.horloge = horloge;
    }

    public DefinitionDeCycleDeVie enVigueur(IdentifiantEtablissement etablissement, String objet) {
        return depot.versions(etablissement, objet).stream().findFirst()
                .orElseGet(() -> semer(etablissement, objet(objet)));
    }

    /**
     * La version qu'une instance a retenue. Les tâches antérieures à DYN-08 retiennent la version 1,
     * le cycle par défaut : elle est semée ici si l'établissement n'a encore rien lu.
     */
    public DefinitionDeCycleDeVie version(IdentifiantEtablissement etablissement, String objet, int version) {
        enVigueur(etablissement, objet);
        return depot.version(etablissement, objet, version).orElseThrow(() -> new CycleDeVieInvalide("refus.application.cyclevie.version-cycle-existe",
                "La version {{version}} du cycle « {{objet}} » n'existe pas.",
                ParametreDeRefus.nombre("version", version),
                ParametreDeRefus.texte("objet", String.valueOf(objet))));
    }

    public List<DefinitionDeCycleDeVie> versions(IdentifiantEtablissement etablissement, String objet) {
        enVigueur(etablissement, objet);
        return depot.versions(etablissement, objet);
    }

    public ObjetACycleDeVie objet(String cle) {
        ObjetACycleDeVie objet = objets.get(cle);
        if (objet == null) {
            throw new CycleDeVieInvalide("refus.application.cyclevie.objet-suit-cycle-vie-nomme",
                    "Aucun objet ne suit un cycle de vie nommé « {{cle}} ».",
                    ParametreDeRefus.texte("cle", String.valueOf(cle)));
        }
        return objet;
    }

    public List<ObjetACycleDeVie> objets() {
        return objets.values().stream().sorted(java.util.Comparator.comparing(ObjetACycleDeVie::cle)).toList();
    }

    /** Vrai si l'établissement a publié cette version lui-même, plutôt que de recevoir le cycle par défaut. */
    static boolean estConfiguree(DefinitionDeCycleDeVie version) {
        return !AUTEUR_DU_DEFAUT.equals(version.publiePar());
    }

    /** Valide et publie la version suivante de l'établissement. */
    DefinitionDeCycleDeVie publier(IdentifiantEtablissement etablissement, String objet,
                                   DefinitionDeCycleDeVie.Contenu contenu, String auteur) {
        int suivante = enVigueur(etablissement, objet).version() + 1;
        DefinitionDeCycleDeVie publiee = DefinitionDeCycleDeVie.publier(objet(objet), contenu,
                new DefinitionDeCycleDeVie.Publication(suivante, auteur, horloge.instant(),
                        permissionsDeclarees::contains));
        if (!depot.publier(etablissement, publiee)) {
            throw new CycleDeVieInvalide("refus.application.cyclevie.autre-version-vient-publiee-rechargez-avant-publier",
                    "Une autre version de « {{objet}} » vient d'être publiée : rechargez avant de publier.",
                    ParametreDeRefus.texte("objet", String.valueOf(objet)));
        }
        return publiee;
    }

    private DefinitionDeCycleDeVie semer(IdentifiantEtablissement etablissement, ObjetACycleDeVie objet) {
        DefinitionDeCycleDeVie defaut = DefinitionDeCycleDeVie.publier(objet, objet.parDefaut(),
                new DefinitionDeCycleDeVie.Publication(1, AUTEUR_DU_DEFAUT, horloge.instant(),
                        permissionsDeclarees::contains));
        // Deux premières lectures simultanées sèment la même version 1 : la seconde relit la première.
        if (!depot.publier(etablissement, defaut)) {
            return depot.version(etablissement, objet.cle(), 1).orElseThrow();
        }
        return defaut;
    }
}
