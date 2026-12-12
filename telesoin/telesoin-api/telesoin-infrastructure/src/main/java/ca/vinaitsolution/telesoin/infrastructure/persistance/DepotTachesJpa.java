package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.cyclevie.PositionDansLeCycle;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.Page;
import ca.vinaitsolution.telesoin.domain.partage.Pagination;
import ca.vinaitsolution.telesoin.domain.partage.PorteeDeLecture;
import ca.vinaitsolution.telesoin.domain.tache.DepotTaches;
import ca.vinaitsolution.telesoin.domain.tache.EtatTache;
import ca.vinaitsolution.telesoin.domain.tache.HistoriqueDeTache;
import ca.vinaitsolution.telesoin.domain.tache.Tache;
import ca.vinaitsolution.telesoin.domain.tache.TransitionDeTache;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Adaptateur des tâches.
 *
 * <p>Le filtrage et le tri sont exécutés en base. Trier une page déjà reçue donnerait une liste juste
 * page par page et fausse dans l'ensemble : la tâche la plus urgente pourrait se trouver en page 3.
 */
@Repository
public class DepotTachesJpa implements DepotTaches {

    /** UUID neutre pour les filtres inactifs — PostgreSQL refuse de typer un paramètre nul. */
    private static final UUID IDENTIFIANT_NEUTRE =
            UUID.fromString("00000000-0000-0000-0000-000000000000");

    private final Repositories.TacheRepository taches;
    private final Repositories.TransitionDeTacheRepository historiques;
    private final Repositories.ConsultationDeTacheRepository consultations;
    private final Clock horloge;

    public DepotTachesJpa(Repositories.TacheRepository taches,
                          Repositories.TransitionDeTacheRepository historiques,
                          Repositories.ConsultationDeTacheRepository consultations, Clock horloge) {
        this.taches = taches;
        this.historiques = historiques;
        this.consultations = consultations;
        this.horloge = horloge;
    }

    /**
     * L'état courant de la tâche est mis à jour; son historique, en ajout seul (DYN-08), ne reçoit
     * que les pas qu'il n'a pas encore. Les reconnaître par leur identifiant, plutôt que par leur
     * nombre : la tâche ne porte que les pas faits depuis sa relecture, et un second enregistrement
     * du même objet ne doit rien écrire.
     */
    @Override
    @Transactional
    public void enregistrer(Tache tache) {
        TacheJpa entite = taches.findById(tache.identifiant()).orElseGet(TacheJpa::new);
        entite.setIdentifiant(tache.identifiant());
        entite.setUsagerId(tache.usager().valeur());
        entite.setEtablissement(tache.etablissement().code());
        entite.setLibelle(tache.libelle());
        entite.setEcheance(tache.echeance());
        entite.setAssigneA(tache.assigneA().orElse(null));
        entite.setEquipeAssignee(tache.equipeAssignee().map(IdentifiantEquipe::valeur).orElse(null));
        entite.setEtat(tache.etat());
        entite.setEtatDuCycle(tache.position().etat());
        entite.setVersionDuCycle(tache.position().version());
        entite.setOrigine(tache.origine());
        entite.setFaitDeclencheur(tache.faitDeclencheur().orElse(null));
        entite.setMotifDeCloture(tache.motifDeCloture().orElse(null));
        entite.setCloturePar(tache.cloturePar().orElse(null));
        entite.setClotureeA(tache.clotureeA().orElse(null));
        entite.setCreePar(tache.creePar());
        entite.setCreeeA(tache.creeeA());
        taches.save(entite);
        List<UUID> consignees = historiques.consignees(tache.identifiant());
        int rang = consignees.size();
        for (TransitionDeTache pas : tache.transitionsEmpruntees()) {
            if (!consignees.contains(pas.identifiant())) {
                historiques.save(new TransitionDeTacheJpa(pas, tache, ++rang));
            }
        }
    }

    @Override
    @Transactional(readOnly = true)
    public HistoriqueDeTache historique(ContexteAutorisation contexte, UUID tache) {
        return new HistoriqueDeTache(historiques.historique(tache, contexte.etablissement().code()).stream()
                .map(TransitionDeTacheJpa::versDomaine).toList());
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<Tache> tache(ContexteAutorisation contexte, UUID identifiant) {
        return taches.findByIdentifiantAndEtablissement(identifiant, contexte.etablissement().code())
                .map(DepotTachesJpa::versDomaine);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<Tache> file(ContexteAutorisation contexte, CritereTaches critere,
                            PorteeDeLecture portee, Pagination pagination) {
        PorteeEnRequete visible = PorteeEnRequete.de(portee);
        boolean sansEtat = critere.etat() == null;
        boolean sansUsager = critere.usager() == null;
        boolean sansAssigne = critere.assigneA() == null || critere.assigneA().isBlank();

        var resultat = taches.file(contexte.etablissement().code(),
                sansEtat, sansEtat ? EtatTache.A_FAIRE : critere.etat(),
                sansUsager, sansUsager ? IDENTIFIANT_NEUTRE : critere.usager().valeur(),
                sansAssigne, sansAssigne ? "" : critere.assigneA(),
                critere.seulementEnRetard(), horloge.instant(), visible.limitee(), visible.equipes(),
                PageRequest.of(pagination.numeroPage(), pagination.taillePage()));

        return Page.de(resultat.getContent().stream().map(DepotTachesJpa::versDomaine).toList(),
                pagination, resultat.getTotalElements());
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<Tache> ouverteFor(ContexteAutorisation contexte, UUID faitDeclencheur) {
        return taches.ouvertesPourLeFait(contexte.etablissement().code(), faitDeclencheur).stream()
                .findFirst().map(DepotTachesJpa::versDomaine);
    }

    @Override
    @Transactional(readOnly = true)
    public CompteursTaches compteurs(ContexteAutorisation contexte, PorteeDeLecture portee) {
        String etablissement = contexte.etablissement().code();
        Instant maintenant = horloge.instant();
        PorteeEnRequete visible = PorteeEnRequete.de(portee);
        return new CompteursTaches(
                taches.compterOuvertes(etablissement, visible.limitee(), visible.equipes()),
                taches.compterEnRetard(etablissement, maintenant, visible.limitee(), visible.equipes()),
                taches.compterFaitesDepuis(etablissement, maintenant.minus(Duration.ofDays(30)),
                        visible.limitee(), visible.equipes()),
                taches.compterAVoir(etablissement, contexte.identifiantUtilisateur(), visible.limitee(),
                        visible.equipes()));
    }

    /**
     * Seule la première ouverture est gardée : la tâche est vue une fois pour toutes. Deux onglets qui l'ouvrent en
     * même temps se disputent la même clé; le perdant n'a rien à consigner, et son refus n'est pas une erreur.
     */
    @Override
    public void consignerLaConsultation(ContexteAutorisation contexte, UUID tache, Instant consulteeA) {
        var cle = new ConsultationDeTacheJpa.Cle(tache, contexte.identifiantUtilisateur());
        if (consultations.existsById(cle)) {
            return;
        }
        try {
            consultations.save(new ConsultationDeTacheJpa(tache, contexte.identifiantUtilisateur(),
                    contexte.etablissement().code(), consulteeA));
        } catch (DataIntegrityViolationException dejaConsignee) {
            // Consignée entre-temps par l'autre onglet ou l'autre appareil : c'est ce qu'on voulait.
        }
    }

    @Override
    @Transactional(readOnly = true)
    public Set<UUID> consulteesParmi(ContexteAutorisation contexte, Collection<UUID> lesTaches) {
        if (lesTaches.isEmpty()) {
            return Set.of();
        }
        return new HashSet<>(consultations.consulteesParmi(contexte.etablissement().code(),
                contexte.identifiantUtilisateur(), lesTaches));
    }

    private static Tache versDomaine(TacheJpa entite) {
        return Tache.reconstituer(entite.getIdentifiant(),
                new IdentifiantUsager(entite.getUsagerId()),
                new IdentifiantEtablissement(entite.getEtablissement()), entite.getOrigine(),
                entite.getFaitDeclencheur(), entite.getCreePar(), entite.getCreeeA(),
                new Tache.EtatPersisteTache(entite.getEtat(),
                        new PositionDansLeCycle(entite.getEtatDuCycle(), entite.getVersionDuCycle()),
                        entite.getLibelle(), entite.getEcheance(), entite.getAssigneA(),
                        entite.getEquipeAssignee() == null ? null
                                : new IdentifiantEquipe(entite.getEquipeAssignee()),
                        new Tache.Cloture(entite.getMotifDeCloture(), entite.getCloturePar(),
                                entite.getClotureeA())));
    }
}
