package ca.vinaitsolution.telesoin.application.doubles;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.usager.DepotRepresentations;
import ca.vinaitsolution.telesoin.domain.usager.Representation;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Représentations en mémoire (US-646), cloisonnées comme le dépôt JPA et copiées à l'écriture comme à la lecture : une
 * fin appliquée en mémoire mais non écrite laisserait la représentation valoir, sans qu'aucun essai le voie.
 */
public final class RepresentationsEnMemoire implements DepotRepresentations {

    public final List<Representation> contenu = new ArrayList<>();

    @Override
    public void enregistrer(Representation representation) {
        contenu.removeIf(existante -> existante.identifiant().equals(representation.identifiant()));
        contenu.add(copie(representation));
    }

    @Override
    public List<Representation> deLaFiche(ContexteAutorisation contexte, IdentifiantUsager usager) {
        return contenu.stream().filter(representation -> representation.usager().equals(usager))
                .filter(representation -> representation.etablissement().equals(contexte.etablissement()))
                .sorted(Comparator.comparing((Representation representation) -> representation.designation().le())
                        .reversed())
                .map(RepresentationsEnMemoire::copie).toList();
    }

    @Override
    public Optional<Representation> enAttenteDeLInvitation(ContexteAutorisation contexte, UUID invitation) {
        return contenu.stream().filter(representation -> representation.etablissement().equals(contexte.etablissement()))
                .filter(representation -> representation.lien().invitation().filter(invitation::equals).isPresent())
                .filter(representation -> representation.lien().compte().isEmpty() && representation.estEnVigueur())
                .findFirst().map(RepresentationsEnMemoire::copie);
    }

    @Override
    public List<Representation> enVigueur(ContexteAutorisation contexte) {
        return contenu.stream().filter(representation -> representation.etablissement().equals(contexte.etablissement()))
                .filter(Representation::estEnVigueur)
                .sorted(Comparator.comparing((Representation representation) -> representation.designation().le()))
                .map(RepresentationsEnMemoire::copie).toList();
    }

    private static Representation copie(Representation representation) {
        return Representation.reconstituer(representation.identifiant(), new Representation.Ouverture(
                representation.usager(), representation.etablissement(), representation.nom()),
                new Representation.Etat(representation.titre(), representation.lien(), new Representation.Suite(
                        representation.designation(), representation.derniereRevue(), representation.avis(),
                        representation.fin())));
    }
}
