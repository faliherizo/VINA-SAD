package ca.vinaitsolution.telesoin.domain.usager;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Port : les représentations des usagers, dans l'établissement du contexte (US-646). Rien ne s'y efface. */
public interface DepotRepresentations {

    void enregistrer(Representation representation);

    /** Les représentations de cette fiche, en vigueur ou terminées, les plus récentes d'abord. */
    List<Representation> deLaFiche(ContexteAutorisation contexte, IdentifiantUsager usager);

    /** La représentation désignée par cette invitation, si elle attend encore l'activation. */
    Optional<Representation> enAttenteDeLInvitation(ContexteAutorisation contexte, UUID invitation);

    /** Les représentations de l'établissement qui n'ont pas pris fin, pour le traitement quotidien. */
    List<Representation> enVigueur(ContexteAutorisation contexte);
}
