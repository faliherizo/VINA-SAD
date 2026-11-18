package ca.vinaitsolution.telesoin.application.doubles;

import ca.vinaitsolution.telesoin.application.cyclevie.CyclesDeVie;
import ca.vinaitsolution.telesoin.application.cyclevie.PermissionsExigibles;
import ca.vinaitsolution.telesoin.domain.cyclevie.DefinitionDeCycleDeVie;
import ca.vinaitsolution.telesoin.domain.cyclevie.DepotCyclesDeVie;
import ca.vinaitsolution.telesoin.domain.identite.CatalogueDesPermissions;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.plateforme.CatalogueDesModules;
import ca.vinaitsolution.telesoin.domain.plateforme.DescripteurDeModule;
import ca.vinaitsolution.telesoin.domain.tache.CycleDeVieDesTaches;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * Cycles de vie d'essai (DYN-08) : le cycle des tâches, semé comme en production, dans un dépôt en
 * mémoire fidèle au contrat — ajout seul, refus d'un numéro déjà publié.
 */
public final class CyclesDeVieDEssai implements DepotCyclesDeVie {

    public static final String PERMISSION_DES_TACHES = "telesurveillance.taches.gerer";
    public static final String PERMISSION_MEDICALE = "dossier-sante.dossier.consigner";

    private record Ligne(IdentifiantEtablissement etablissement, DefinitionDeCycleDeVie definition) {
    }

    private final List<Ligne> lignes = new ArrayList<>();
    private final CyclesDeVie cycles;
    private final PermissionsExigibles permissions;

    public CyclesDeVieDEssai() {
        this(Clock.fixed(Instant.parse("2027-01-01T00:00:00Z"), ZoneOffset.UTC));
    }

    public CyclesDeVieDEssai(Clock horloge) {
        CatalogueDesModules modules = CatalogueDesModules.constituer(List.of(
                DescripteurDeModule.declarer("telesurveillance", "1", Set.of(), Set.of("tache"), true)
                        .avecPermissions("taches.gerer"),
                DescripteurDeModule.declarer("dossier-sante", "1", Set.of(), Set.of("sante"), true)
                        .avecPermissions("dossier.consigner")));
        cycles = new CyclesDeVie(List.of(CycleDeVieDesTaches.DECLARATION), this, modules, horloge);
        permissions = CatalogueDesPermissions.depuis(modules)::composables;
    }

    public CyclesDeVie cycles() {
        return cycles;
    }

    /** Les permissions qu'un rôle d'établissement peut porter, tirées des mêmes modules. */
    public PermissionsExigibles permissions() {
        return permissions;
    }

    @Override
    public List<DefinitionDeCycleDeVie> versions(IdentifiantEtablissement etablissement, String objet) {
        return lignes.stream()
                .filter(ligne -> ligne.etablissement().equals(etablissement) && ligne.definition().objet().equals(objet))
                .map(Ligne::definition)
                .sorted(Comparator.comparingInt(DefinitionDeCycleDeVie::version).reversed())
                .toList();
    }

    @Override
    public Optional<DefinitionDeCycleDeVie> version(IdentifiantEtablissement etablissement, String objet, int version) {
        return versions(etablissement, objet).stream().filter(definition -> definition.version() == version).findFirst();
    }

    @Override
    public boolean publier(IdentifiantEtablissement etablissement, DefinitionDeCycleDeVie definition) {
        if (version(etablissement, definition.objet(), definition.version()).isPresent()) {
            return false;
        }
        lignes.add(new Ligne(etablissement, definition));
        return true;
    }
}
