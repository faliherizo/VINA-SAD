package ca.vinaitsolution.telesoin.application.doubles;

import ca.vinaitsolution.telesoin.domain.demande.CategorieDeFile;
import ca.vinaitsolution.telesoin.domain.demande.ChangementDePriorite;
import ca.vinaitsolution.telesoin.domain.demande.CommentaireDOrientation;
import ca.vinaitsolution.telesoin.domain.demande.DemandeDeService;
import ca.vinaitsolution.telesoin.domain.demande.DepotDemandes;
import ca.vinaitsolution.telesoin.domain.demande.DepotListesDAttente;
import ca.vinaitsolution.telesoin.domain.demande.DepotOrientations;
import ca.vinaitsolution.telesoin.domain.demande.Destinataire;
import ca.vinaitsolution.telesoin.domain.demande.EvenementDeDemande;
import ca.vinaitsolution.telesoin.domain.demande.InscriptionEnListeDAttente;
import ca.vinaitsolution.telesoin.domain.demande.OrientationDeDemande;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.Page;
import ca.vinaitsolution.telesoin.domain.partage.Pagination;
import ca.vinaitsolution.telesoin.domain.partage.PorteeDeLecture;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Stream;

/**
 * Demandes, orientations et listes d'attente en mémoire, fidèles aux contrats des ports (ADR-0029) :
 * historiques en ajout seul, lecture dans l'établissement du contexte, catégories de la file calculées
 * par la règle du domaine. L'ordre par rang de priorité, lui, est éprouvé sur PostgreSQL : ici la file
 * se range par échéance puis par réception.
 */
public final class DemandesEnMemoire {

    private DemandesEnMemoire() {
    }

    public static final class Demandes implements DepotDemandes {

        private final Map<UUID, DemandeDeService> contenu = new LinkedHashMap<>();
        private final Map<UUID, List<EvenementDeDemande>> historiques = new LinkedHashMap<>();

        @Override
        public void enregistrer(DemandeDeService demande) {
            contenu.put(demande.identifiant(), demande);
            List<EvenementDeDemande> lignes = historiques.computeIfAbsent(demande.identifiant(), cle -> new ArrayList<>());
            demande.nouveauxEvenements().stream()
                    .filter(ligne -> lignes.stream().noneMatch(deja -> deja.identifiant().equals(ligne.identifiant())))
                    .forEach(lignes::add);
        }

        /** Relue comme d'une base : une copie, que modifier ne change pas tant qu'on ne l'enregistre pas. */
        @Override
        public Optional<DemandeDeService> demande(ContexteAutorisation contexte, UUID identifiant) {
            return Optional.ofNullable(contenu.get(identifiant))
                    .filter(demande -> demande.etablissement().equals(contexte.etablissement()))
                    .map(Demandes::copie);
        }

        private static DemandeDeService copie(DemandeDeService d) {
            DemandeDeService.Priorisation priorisation = new DemandeDeService.Priorisation(d.priorite(),
                    d.echeance().orElse(null));
            return DemandeDeService.reconstituer(new DemandeDeService.Reception(d.identifiant(), d.usager(),
                    d.etablissement(), d.rattachements(), priorisation, d.objet(), d.elementsManquants().orElse(null),
                    d.equipe(), d.recueA()), new DemandeDeService.EtatPersiste(priorisation, d.equipe(),
                    d.intervenant().orElse(null), d.elementsManquants().orElse(null), d.nature(), d.position(),
                    d.premiereInterventionA().orElse(null)));
        }

        @Override
        public List<DemandeDeService> deLUsager(ContexteAutorisation contexte, IdentifiantUsager usager) {
            return contenu.values().stream()
                    .filter(demande -> demande.etablissement().equals(contexte.etablissement()))
                    .filter(demande -> demande.usager().equals(usager))
                    .sorted(Comparator.comparing(DemandeDeService::recueA).reversed()).map(Demandes::copie).toList();
        }

        @Override
        public List<EvenementDeDemande> historique(ContexteAutorisation contexte, UUID demande) {
            return demande(contexte, demande).map(lue -> List.copyOf(historiques.get(demande))).orElse(List.of());
        }

        @Override
        public Page<DemandeDeService> file(ContexteAutorisation contexte, Critere critere, PorteeDeLecture portee,
                                           Pagination pagination) {
            List<DemandeDeService> retenues = visibles(contexte, portee)
                    .filter(demande -> critere.service().map(demande.rattachements().service()::equals).orElse(true))
                    .filter(demande -> critere.territoire().map(code -> demande.rattachements().territoire()
                            .map(code::equals).orElse(false)).orElse(true))
                    .filter(demande -> releve(demande, critere.categorie(), critere.lecture()))
                    .sorted(Comparator.comparing((DemandeDeService d) -> d.echeance().orElse(Instant.MAX))
                            .thenComparing(DemandeDeService::recueA))
                    .toList();
            List<DemandeDeService> page = retenues.stream().skip(pagination.decalage()).limit(pagination.taillePage())
                    .toList();
            return Page.de(page, pagination, retenues.size());
        }

        @Override
        public Map<CategorieDeFile, Long> compteurs(ContexteAutorisation contexte, Lecture lecture,
                                                    PorteeDeLecture portee) {
            Map<CategorieDeFile, Long> compteurs = new EnumMap<>(CategorieDeFile.class);
            for (CategorieDeFile categorie : CategorieDeFile.values()) {
                compteurs.put(categorie, visibles(contexte, portee).filter(d -> releve(d, categorie, lecture)).count());
            }
            return compteurs;
        }

        private Stream<DemandeDeService> visibles(ContexteAutorisation contexte, PorteeDeLecture portee) {
            return contenu.values().stream().filter(d -> d.etablissement().equals(contexte.etablissement()))
                    .filter(d -> portee.couvre(Optional.of(d.equipe())));
        }

        private static boolean releve(DemandeDeService demande, CategorieDeFile categorie, Lecture lecture) {
            return demande.relevDe(categorie, lecture.maintenant(),
                    lecture.prioritesUrgentes().contains(demande.priorite()));
        }
    }

    public static final class Orientations implements DepotOrientations {

        private final Map<UUID, OrientationDeDemande> contenu = new LinkedHashMap<>();
        private final List<CommentaireDOrientation> commentaires = new ArrayList<>();
        /** Simule une réponse concurrente : la prochaine inscription d'une réponse est refusée. */
        public boolean reponseConcurrente;

        @Override
        public void proposer(OrientationDeDemande orientation) {
            contenu.put(orientation.identifiant(), orientation);
        }

        @Override
        public boolean repondre(OrientationDeDemande repondue) {
            if (reponseConcurrente || !contenu.get(repondue.identifiant()).estEnAttenteDeReponse()) {
                return false;
            }
            contenu.put(repondue.identifiant(), repondue);
            return true;
        }

        @Override
        public void commenter(CommentaireDOrientation commentaire) {
            commentaires.add(commentaire);
        }

        @Override
        public Optional<OrientationDeDemande> orientation(ContexteAutorisation contexte, UUID identifiant) {
            return Optional.ofNullable(contenu.get(identifiant))
                    .filter(orientation -> orientation.etablissement().equals(contexte.etablissement()));
        }

        @Override
        public List<OrientationDeDemande> deLaDemande(ContexteAutorisation contexte, UUID demande) {
            return contenu.values().stream().filter(o -> o.etablissement().equals(contexte.etablissement()))
                    .filter(o -> o.demande().equals(demande))
                    .sorted(Comparator.comparing((OrientationDeDemande o) -> o.proposition().le()).reversed()).toList();
        }

        @Override
        public List<OrientationDeDemande> enAttente(ContexteAutorisation contexte, PorteeDeLecture portee) {
            return contenu.values().stream().filter(o -> o.etablissement().equals(contexte.etablissement()))
                    .filter(OrientationDeDemande::estEnAttenteDeReponse)
                    .filter(o -> o.destinataire() instanceof Destinataire.Equipe equipe
                            && portee.couvre(Optional.of(equipe.equipe())))
                    .sorted(Comparator.comparing(o -> o.proposition().le())).toList();
        }

        @Override
        public List<OrientationDeDemande> duPartenaire(ContexteAutorisation contexte, UUID partenaire) {
            Destinataire attendu = new Destinataire.Partenaire(partenaire);
            return contenu.values().stream().filter(o -> o.etablissement().equals(contexte.etablissement()))
                    .filter(o -> o.destinataire().equals(attendu))
                    .sorted(Comparator.comparing((OrientationDeDemande o) -> o.proposition().le()).reversed()).toList();
        }

        @Override
        public List<CommentaireDOrientation> commentaires(ContexteAutorisation contexte, Collection<UUID> orientations) {
            return commentaires.stream().filter(c -> orientations.contains(c.orientation())).toList();
        }
    }

    public static final class Listes implements DepotListesDAttente {

        private final Map<UUID, InscriptionEnListeDAttente> contenu = new LinkedHashMap<>();
        private final Map<UUID, List<ChangementDePriorite>> historiques = new LinkedHashMap<>();

        @Override
        public void enregistrer(InscriptionEnListeDAttente inscription) {
            contenu.put(inscription.identifiant(), inscription);
            List<ChangementDePriorite> lignes = historiques.computeIfAbsent(inscription.identifiant(),
                    cle -> new ArrayList<>());
            inscription.nouveauxChangements().stream()
                    .filter(ligne -> lignes.stream().noneMatch(deja -> deja.identifiant().equals(ligne.identifiant())))
                    .forEach(lignes::add);
        }

        @Override
        public Optional<InscriptionEnListeDAttente> inscription(ContexteAutorisation contexte, UUID identifiant) {
            return Optional.ofNullable(contenu.get(identifiant))
                    .filter(i -> i.fiche().etablissement().equals(contexte.etablissement()))
                    .map(i -> InscriptionEnListeDAttente.reconstituer(i.fiche(), i.priorite(), i.sortie().orElse(null)));
        }

        @Override
        public Optional<InscriptionEnListeDAttente> activeDe(ContexteAutorisation contexte, UUID demande) {
            return contenu.values().stream().filter(i -> i.fiche().etablissement().equals(contexte.etablissement()))
                    .filter(i -> i.fiche().demande().equals(demande)).filter(InscriptionEnListeDAttente::estActive)
                    .findFirst();
        }

        @Override
        public Page<InscriptionEnListeDAttente> liste(ContexteAutorisation contexte, IdentifiantValeur service,
                                                      PorteeDeLecture portee, Pagination pagination) {
            List<InscriptionEnListeDAttente> retenues = contenu.values().stream()
                    .filter(i -> i.fiche().etablissement().equals(contexte.etablissement()))
                    .filter(i -> i.fiche().service().equals(service)).filter(InscriptionEnListeDAttente::estActive)
                    .filter(i -> portee.couvre(Optional.of(i.fiche().equipe())))
                    .sorted(Comparator.comparing(i -> i.fiche().inscriteA())).toList();
            return Page.de(retenues.stream().skip(pagination.decalage()).limit(pagination.taillePage()).toList(),
                    pagination, retenues.size());
        }

        @Override
        public List<ChangementDePriorite> historique(ContexteAutorisation contexte, UUID inscription) {
            return inscription(contexte, inscription).map(i -> List.copyOf(historiques.get(inscription)))
                    .orElse(List.of());
        }
    }
}
