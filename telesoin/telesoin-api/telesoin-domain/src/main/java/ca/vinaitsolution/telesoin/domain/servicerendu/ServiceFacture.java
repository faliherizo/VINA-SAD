package ca.vinaitsolution.telesoin.domain.servicerendu;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

/**
 * Un service facturé par un prestataire (critères 7.4 et 9.1, ADR-0071) : une ligne d'une facture reçue, telle que la
 * file des écarts la lit — l'usager et le service reconnus s'ils le sont, le jour, et les écarts que le rapprochement
 * de la facture y a trouvés (ADR-0067). Une copie : la file des écarts ne lit pas les factures elles-mêmes.
 *
 * @param codeDeService le code facturé, tel quel, pour le dire même s'il n'est pas reconnu
 * @param ecarts        les écarts de la ligne, en clair; vide si elle concorde
 */
public record ServiceFacture(String facture, String prestataire, int rang, Optional<IdentifiantUsager> usager,
                             LocalDate jour, Optional<IdentifiantValeur> service, String codeDeService,
                             List<String> ecarts) {

    public ServiceFacture {
        if (facture == null || facture.isBlank() || prestataire == null || prestataire.isBlank() || rang < 1
                || jour == null || codeDeService == null || codeDeService.isBlank()) {
            throw new RegleMetierViolee("refus.domaine.servicerendu.service-facture-nomme-sa-facture-son-prestataire",
                    "Un service facturé nomme sa facture, son prestataire, son rang, son jour et "
                    + "son service.");
        }
        usager = usager == null ? Optional.empty() : usager;
        service = service == null ? Optional.empty() : service;
        ecarts = ecarts == null ? List.of() : List.copyOf(ecarts);
    }

    public boolean concorde() {
        return ecarts.isEmpty();
    }

    /** Vrai si la ligne facture cette occurrence : même usager, même jour, et ce service. */
    public boolean facture(OccurrencePrevue prevue, IdentifiantValeur serviceRendu) {
        return usager.isPresent() && usager.equals(prevue.usager()) && jour.equals(prevue.jour())
                && service.filter(serviceRendu::equals).isPresent();
    }
}
