package ca.vinaitsolution.telesoin.domain.plateforme;

import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.SortedSet;
import java.util.TreeMap;
import java.util.TreeSet;

/**
 * Catalogue des modules que le code déployé sait offrir (US-103, ADR-0005).
 *
 * <p>Il se valide à sa constitution, c'est-à-dire au démarrage : une clé ou un contexte déclaré
 * deux fois, une dépendance vers un module absent, un cycle — l'application refuse de démarrer
 * plutôt que de laisser activer, plus tard, un module qui ne pourrait pas fonctionner.
 */
public final class CatalogueDesModules {

    private final Map<CleDeModule, DescripteurDeModule> modules;
    private final Map<String, CleDeModule> proprietaires;

    private CatalogueDesModules(Map<CleDeModule, DescripteurDeModule> modules,
                                Map<String, CleDeModule> proprietaires) {
        this.modules = modules;
        this.proprietaires = proprietaires;
    }

    public static CatalogueDesModules constituer(Collection<DescripteurDeModule> declarations) {
        Map<CleDeModule, DescripteurDeModule> modules = new TreeMap<>();
        Map<String, CleDeModule> proprietaires = new HashMap<>();
        for (DescripteurDeModule declaration : declarations) {
            if (modules.putIfAbsent(declaration.cle(), declaration) != null) {
                throw new DeclarationEnDouble("refus.domaine.plateforme.module-declare-deux-fois",
                        "Le module « {{cle}} » est déclaré deux fois.",
                        ParametreDeRefus.texte("cle", String.valueOf(declaration.cle())));
            }
            for (String contexte : declaration.contextes()) {
                CleDeModule autre = proprietaires.putIfAbsent(contexte, declaration.cle());
                if (autre != null) {
                    throw new DeclarationEnDouble("refus.domaine.plateforme.contexte-revendique",
                            "Le contexte « {{contexte}} » est revendiqué par « {{autre}} » et par « {{cle}} ».",
                            ParametreDeRefus.texte("contexte", String.valueOf(contexte)),
                            ParametreDeRefus.texte("autre", String.valueOf(autre)),
                            ParametreDeRefus.texte("cle", String.valueOf(declaration.cle())));
                }
            }
        }
        CatalogueDesModules catalogue = new CatalogueDesModules(modules, proprietaires);
        catalogue.exigerUnGrapheValide();
        return catalogue;
    }

    public List<DescripteurDeModule> modules() {
        return List.copyOf(modules.values());
    }

    public Optional<CleDeModule> proprietaireDe(String contexte) {
        return Optional.ofNullable(proprietaires.get(contexte));
    }

    /** Modules requis par {@code cle}, directement ou non — sans {@code cle} elle-même. */
    public SortedSet<CleDeModule> fermetureDesDependances(CleDeModule cle) {
        SortedSet<CleDeModule> atteints = new TreeSet<>();
        List<CleDeModule> aVisiter = new ArrayList<>(descripteur(cle).dependances());
        while (!aVisiter.isEmpty()) {
            CleDeModule suivant = aVisiter.removeLast();
            if (atteints.add(suivant)) {
                aVisiter.addAll(modules.get(suivant).dependances());
            }
        }
        return atteints;
    }

    /**
     * Rapproche le catalogue persisté de celui du code (RG-103-4).
     *
     * <p>Déclaré : la ligne prend la déclaration courante et garde sa date d'apparition; un module
     * retiré puis redéclaré redevient disponible. Absent du code : la ligne est datée de son
     * retrait, une seule fois — jamais supprimée.
     *
     * @return les lignes à écrire, triées par clé
     */
    public List<ModuleAuCatalogue> rapprocher(Collection<ModuleAuCatalogue> persistes,
                                              Instant maintenant) {
        Map<CleDeModule, ModuleAuCatalogue> resultat = new TreeMap<>();
        for (ModuleAuCatalogue persiste : persistes) {
            if (!modules.containsKey(persiste.cle())) {
                resultat.put(persiste.cle(),
                        persiste.estRetire() ? persiste : persiste.retireLe(maintenant));
            } else {
                resultat.put(persiste.cle(),
                        ModuleAuCatalogue.depuis(modules.get(persiste.cle()), persiste.declareA()));
            }
        }
        modules.values().forEach(declaration -> resultat.putIfAbsent(declaration.cle(),
                ModuleAuCatalogue.depuis(declaration, maintenant)));
        return List.copyOf(resultat.values());
    }

    /** Un module inconnu du catalogue n'est pas un socle; il ne s'active pas non plus. */
    public boolean estSocle(CleDeModule cle) {
        DescripteurDeModule descripteur = modules.get(cle);
        return descripteur != null && descripteur.socle();
    }

    /** Module d'IA soumis à l'autorisation écrite de l'organisme (Contrat 10.26). */
    public boolean exigeUneAutorisationIa(CleDeModule cle) {
        DescripteurDeModule descripteur = modules.get(cle);
        return descripteur != null && descripteur.requiertAutorisationIa();
    }

    public DescripteurDeModule descripteur(CleDeModule cle) {
        DescripteurDeModule descripteur = modules.get(cle);
        if (descripteur == null) {
            throw new DependanceInvalide("refus.domaine.plateforme.module-inconnu-catalogue",
                    "Module inconnu du catalogue : « {{cle}} ».",
                    ParametreDeRefus.texte("cle", String.valueOf(cle)));
        }
        return descripteur;
    }

    private void exigerUnGrapheValide() {
        for (DescripteurDeModule declaration : modules.values()) {
            for (CleDeModule requis : declaration.dependances()) {
                if (!modules.containsKey(requis)) {
                    throw new DependanceInvalide("refus.domaine.plateforme.module-requiert-declare",
                            "Le module « {{cle}} » requiert « {{requis}} », qui n'est pas déclaré.",
                            ParametreDeRefus.texte("cle", String.valueOf(declaration.cle())),
                            ParametreDeRefus.texte("requis", String.valueOf(requis)));
                }
            }
        }
        for (CleDeModule cle : modules.keySet()) {
            if (fermetureDesDependances(cle).contains(cle)) {
                throw new DependanceInvalide("refus.domaine.plateforme.cycle-dependances-requiert",
                        "Cycle de dépendances : « {{cle}} » se requiert lui-même par {{cle2}}.",
                        ParametreDeRefus.texte("cle", String.valueOf(cle)),
                        ParametreDeRefus.texte("cle2", String.valueOf(cheminDuCycle(cle))));
            }
        }
    }

    private List<CleDeModule> cheminDuCycle(CleDeModule depart) {
        return modules.get(depart).dependances().stream()
                .filter(voisin -> fermetureDesDependances(voisin).contains(depart))
                .toList();
    }
}
