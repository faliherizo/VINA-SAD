package ca.vinaitsolution.telesoin.domain.securite;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Port du registre des événements de sécurité : on y ouvre, on y ajoute, on n'y modifie ni n'y efface
 * rien (10.23.05 a iii — préserver les éléments de preuve de l'événement <em>et de sa gestion</em>).
 */
public interface DepotEvenementsDeSecurite {

    /** Événements d'un établissement, du plus récemment ouvert au plus ancien. */
    List<EvenementDeSecurite> de(IdentifiantEtablissement etablissement);

    /** Tout le registre, pour l'exploitation qui le tient — du plus récemment ouvert au plus ancien. */
    List<EvenementDeSecurite> tous();

    /** L'événement, s'il appartient à cet établissement : un identifiant ne traverse pas les cloisons. */
    Optional<EvenementDeSecurite> de(IdentifiantEtablissement etablissement, UUID evenement);

    void ouvrir(EvenementDeSecurite evenement);

    void signaler(UUID evenement, Signalement signalement);

    void inscrire(UUID evenement, InscriptionAuRegistre inscription);

    void rapporter(UUID evenement, RapportPostEvenement rapport);
}
