package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.travaux.DepotFenetresDeTravaux;
import ca.vinaitsolution.telesoin.domain.travaux.FenetreDeTravaux;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Fenêtres de travaux planifiés (Liquibase 231; ADR-0187, ADR-0229). Une fenêtre s'inscrit avec sa portée, puis ne
 * change que par son annulation; la base refuse elle-même tout autre changement et tout retrait.
 *
 * <p>La portée est cloisonnée par établissement (ADR-0090) : sous la session d'une personne, une fenêtre ne montre que
 * l'établissement de celle-ci; l'exploitation, hors cloisonnement, les voit tous.
 */
@Repository
public class DepotFenetresDeTravauxJpa implements DepotFenetresDeTravaux {

    private final FenetresDeTravauxRepository fenetres;
    private final PorteesDesFenetresDeTravauxRepository portees;

    public DepotFenetresDeTravauxJpa(FenetresDeTravauxRepository fenetres,
                                     PorteesDesFenetresDeTravauxRepository portees) {
        this.fenetres = fenetres;
        this.portees = portees;
    }

    @Override
    @Transactional(readOnly = true)
    public List<FenetreDeTravaux> toutes() {
        Map<UUID, Set<IdentifiantEtablissement>> parFenetre = parFenetre(portees.findAll());
        return fenetres.findAllByOrderByDebutDescIdentifiantAsc().stream()
                .map(ligne -> ligne.versDomaine(parFenetre.getOrDefault(ligne.getId(), Set.of())))
                .flatMap(Optional::stream).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<FenetreDeTravaux> parIdentifiant(UUID identifiant) {
        Set<IdentifiantEtablissement> visibles = parFenetre(portees.findByFenetre(identifiant))
                .getOrDefault(identifiant, Set.of());
        return fenetres.findById(identifiant).flatMap(ligne -> ligne.versDomaine(visibles));
    }

    /** Inscrit une fenêtre nouvelle avec sa portée, ou l'annulation d'une fenêtre qui ne l'est pas encore. */
    @Override
    @Transactional
    public void enregistrer(FenetreDeTravaux fenetre) {
        if (fenetre.annulee().isPresent()) {
            FenetreDeTravaux.Signature annulation = fenetre.annulee().get();
            fenetres.annuler(fenetre.identifiant(), annulation.par(), annulation.a());
            return;
        }
        if (!fenetres.existsById(fenetre.identifiant())) {
            fenetres.saveAndFlush(FenetreDeTravauxJpa.annoncee(fenetre));
            fenetre.annonce().portee().etablissements().forEach(etablissement ->
                    portees.save(new PorteeDeFenetreDeTravauxJpa(fenetre.identifiant(), etablissement)));
        }
    }

    private static Map<UUID, Set<IdentifiantEtablissement>> parFenetre(List<PorteeDeFenetreDeTravauxJpa> lignes) {
        return lignes.stream().collect(Collectors.groupingBy(PorteeDeFenetreDeTravauxJpa::fenetre,
                Collectors.mapping(PorteeDeFenetreDeTravauxJpa::etablissement, Collectors.toSet())));
    }
}
