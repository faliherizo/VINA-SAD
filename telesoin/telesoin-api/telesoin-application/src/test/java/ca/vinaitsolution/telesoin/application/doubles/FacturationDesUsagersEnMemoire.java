package ca.vinaitsolution.telesoin.application.doubles;

import ca.vinaitsolution.telesoin.domain.facturationusagers.Avoir;
import ca.vinaitsolution.telesoin.domain.facturationusagers.DeclarationDuTypeDeSuivi;
import ca.vinaitsolution.telesoin.domain.facturationusagers.DepotAvoirs;
import ca.vinaitsolution.telesoin.domain.facturationusagers.DepotGrillesDePrix;
import ca.vinaitsolution.telesoin.domain.facturationusagers.DepotRelevesClos;
import ca.vinaitsolution.telesoin.domain.facturationusagers.DepotTypesDeSuivi;
import ca.vinaitsolution.telesoin.domain.facturationusagers.EmissionConcurrente;
import ca.vinaitsolution.telesoin.domain.facturationusagers.GrilleDePrix;
import ca.vinaitsolution.telesoin.domain.facturationusagers.MoisDeFacturation;
import ca.vinaitsolution.telesoin.domain.facturationusagers.MoisDejaClos;
import ca.vinaitsolution.telesoin.domain.facturationusagers.ReleveClos;
import ca.vinaitsolution.telesoin.domain.facturationusagers.SuiviDuMois;
import ca.vinaitsolution.telesoin.domain.facturationusagers.SuivisDuMois;
import ca.vinaitsolution.telesoin.domain.facturationusagers.TypeDeSuivi;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/** La facturation des usagers en mémoire (US-630), fidèle aux ports : ajout seul, concurrence refusée. */
public final class FacturationDesUsagersEnMemoire
        implements DepotGrillesDePrix, DepotTypesDeSuivi, SuivisDuMois, DepotRelevesClos, DepotAvoirs {

    private final List<GrilleDePrix> grilles = new ArrayList<>();
    private final List<DeclarationDuTypeDeSuivi> declarations = new ArrayList<>();
    private final Map<IdentifiantEtablissement, List<SuiviDuMois>> suivis = new HashMap<>();
    private final List<ReleveClos> releves = new ArrayList<>();
    private final List<Avoir> avoirs = new ArrayList<>();

    /** Les suivis que l'établissement a — le port les filtre par mois. */
    public FacturationDesUsagersEnMemoire suivant(IdentifiantEtablissement etablissement, SuiviDuMois... siens) {
        suivis.computeIfAbsent(etablissement, cle -> new ArrayList<>()).addAll(List.of(siens));
        return this;
    }

    @Override
    public Optional<GrilleDePrix> enVigueur(IdentifiantEtablissement etablissement) {
        return versions(etablissement).stream().findFirst();
    }

    @Override
    public Optional<GrilleDePrix> version(IdentifiantEtablissement etablissement, int version) {
        return versions(etablissement).stream().filter(grille -> grille.version() == version).findFirst();
    }

    @Override
    public List<GrilleDePrix> versions(IdentifiantEtablissement etablissement) {
        return grilles.stream().filter(grille -> grille.etablissement().equals(etablissement))
                .sorted(Comparator.comparingInt(GrilleDePrix::version).reversed()).toList();
    }

    @Override
    public void ajouter(GrilleDePrix grille) {
        if (version(grille.etablissement(), grille.version()).isPresent()) {
            throw new EmissionConcurrente();
        }
        grilles.add(grille);
    }

    @Override
    public void ajouter(DeclarationDuTypeDeSuivi declaration) {
        declarations.add(declaration);
    }

    @Override
    public List<DeclarationDuTypeDeSuivi> historique(IdentifiantEtablissement etablissement, UUID episode) {
        return declarations.stream().filter(d -> d.etablissement().equals(etablissement))
                .filter(d -> d.episode().equals(episode)).toList();
    }

    @Override
    public Map<UUID, TypeDeSuivi> enVigueur(IdentifiantEtablissement etablissement, Collection<UUID> episodes) {
        Map<UUID, TypeDeSuivi> types = new HashMap<>();
        declarations.stream().filter(d -> d.etablissement().equals(etablissement))
                .filter(d -> episodes.contains(d.episode())).forEach(d -> types.put(d.episode(), d.type()));
        return types;
    }

    @Override
    public List<SuiviDuMois> lire(IdentifiantEtablissement etablissement, MoisDeFacturation mois) {
        return suivis.getOrDefault(etablissement, List.of()).stream()
                .filter(suivi -> !suivi.debut().isAfter(mois.dernierJour()))
                .filter(suivi -> suivi.fin() == null || !suivi.fin().isBefore(mois.premierJour())).toList();
    }

    @Override
    public Optional<ReleveClos> de(IdentifiantEtablissement etablissement, MoisDeFacturation mois) {
        return releves.stream().filter(r -> r.totaux().etablissement().equals(etablissement))
                .filter(r -> r.totaux().mois().equals(mois)).findFirst();
    }

    @Override
    public List<ReleveClos> entre(IdentifiantEtablissement etablissement, MoisDeFacturation premier,
                                  MoisDeFacturation dernier) {
        return releves.stream().filter(r -> r.totaux().etablissement().equals(etablissement))
                .filter(r -> !premier.estApres(r.totaux().mois()) && !r.totaux().mois().estApres(dernier))
                .sorted(Comparator.comparing(r -> r.totaux().mois())).toList();
    }

    @Override
    public void ajouter(ReleveClos releve) {
        if (de(releve.totaux().etablissement(), releve.totaux().mois()).isPresent()) {
            throw new MoisDejaClos(releve.totaux().mois());
        }
        releves.add(releve);
    }

    /** Remplace un relevé clos comme le ferait une écriture hors de l'application, pour éprouver l'empreinte. */
    public void alterer(ReleveClos altere) {
        releves.removeIf(r -> r.totaux().etablissement().equals(altere.totaux().etablissement())
                && r.totaux().mois().equals(altere.totaux().mois()));
        releves.add(altere);
    }

    @Override
    public List<Avoir> du(IdentifiantEtablissement etablissement, MoisDeFacturation mois) {
        return avoirs.stream().filter(a -> a.etablissement().equals(etablissement))
                .filter(a -> a.moisCorrige().equals(mois)).sorted(Comparator.comparingInt(Avoir::numero)).toList();
    }

    @Override
    public void ajouter(Avoir avoir) {
        if (du(avoir.etablissement(), avoir.moisCorrige()).stream().anyMatch(a -> a.numero() == avoir.numero())) {
            throw new EmissionConcurrente();
        }
        avoirs.add(avoir);
    }
}
