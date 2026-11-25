package ca.vinaitsolution.telesoin.domain.incident;

import ca.vinaitsolution.telesoin.domain.partage.FenetreTemporelle;
import java.util.List;

/**
 * Port de lecture des incidents d'exploitation, source de la rubrique « incidents significatifs » du rapport
 * d'exploitation (Devis 13.8, 14.4; ADR-0100).
 *
 * <p>Contrat : rend, du plus récent au plus ancien, chaque incident qui a eu cours pendant la période — commencé
 * avant sa fin et, s'il est rétabli, rétabli après son début —, regroupé comme le dit {@link IncidentDExploitation}.
 * Une réalisation peut lire un registre tenu par Télésoin (alimenté par Alertmanager) ou un outil de billetterie;
 * l'appelant n'en sait rien.
 */
public interface SourceDIncidents {

    List<IncidentDExploitation> survenusPendant(FenetreTemporelle periode);
}
