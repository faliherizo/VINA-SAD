package ca.vinaitsolution.telesoin.application.doubles;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.Page;
import ca.vinaitsolution.telesoin.domain.partage.Pagination;
import ca.vinaitsolution.telesoin.domain.usager.DemandeDAccesAuPortail;
import ca.vinaitsolution.telesoin.domain.usager.DepotDemandesDAcces;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * La file des demandes d'accès en mémoire (US-650), cloisonnée comme le dépôt JPA et copiée à l'écriture comme à la
 * lecture : un état changé en mémoire mais non écrit ne se verrait pas autrement.
 */
public final class DemandesDAccesEnMemoire implements DepotDemandesDAcces {

    public final List<DemandeDAccesAuPortail> contenu = new ArrayList<>();

    @Override
    public void enregistrer(DemandeDAccesAuPortail demande) {
        contenu.removeIf(existante -> existante.identifiant().equals(demande.identifiant()));
        contenu.add(copie(demande));
    }

    @Override
    public Optional<DemandeDAccesAuPortail> parIdentifiant(ContexteAutorisation contexte, UUID identifiant) {
        return contenu.stream().filter(demande -> demande.identifiant().equals(identifiant))
                .filter(demande -> demande.etablissement().equals(contexte.etablissement())).findFirst()
                .map(DemandesDAccesEnMemoire::copie);
    }

    @Override
    public Page<DemandeDAccesAuPortail> enAttente(ContexteAutorisation contexte, Instant maintenant,
                                                  Pagination pagination) {
        List<DemandeDAccesAuPortail> retenues = deLEtablissement(contexte.etablissement())
                .filter(demande -> demande.estEnAttenteA(maintenant)).toList();
        return Page.de(retenues.stream().skip((long) pagination.numeroPage() * pagination.taillePage())
                .limit(pagination.taillePage()).toList(), pagination, retenues.size());
    }

    @Override
    public List<DemandeDAccesAuPortail> aExaminer(IdentifiantEtablissement etablissement) {
        return deLEtablissement(etablissement).filter(demande -> demande.suivi().examineeA() == null)
                .filter(demande -> demande.suivi().etat()
                        == ca.vinaitsolution.telesoin.domain.usager.EtatDeLaDemandeDAcces.EN_ATTENTE).toList();
    }

    @Override
    public int epurer(IdentifiantEtablissement etablissement, Instant maintenant) {
        int avant = contenu.size();
        contenu.removeIf(demande -> demande.etablissement().equals(etablissement)
                && !maintenant.isBefore(demande.reception().echeance()));
        return avant - contenu.size();
    }

    private java.util.stream.Stream<DemandeDAccesAuPortail> deLEtablissement(IdentifiantEtablissement etablissement) {
        return contenu.stream().filter(demande -> demande.etablissement().equals(etablissement))
                .sorted(Comparator.comparing((DemandeDAccesAuPortail demande) -> demande.reception().recueA())
                        .thenComparing(DemandeDAccesAuPortail::identifiant))
                .map(DemandesDAccesEnMemoire::copie);
    }

    private static DemandeDAccesAuPortail copie(DemandeDAccesAuPortail demande) {
        return DemandeDAccesAuPortail.reconstituer(demande.identifiant(), demande.etablissement(), demande.saisie(),
                demande.reception(), demande.suivi());
    }
}
