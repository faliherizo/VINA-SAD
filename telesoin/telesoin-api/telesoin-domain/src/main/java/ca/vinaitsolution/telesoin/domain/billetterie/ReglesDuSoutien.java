package ca.vinaitsolution.telesoin.domain.billetterie;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Duration;
import java.time.Instant;
import java.util.Collections;
import java.util.EnumMap;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Stream;

/**
 * Les délais cibles du soutien et le calendrier où ils se comptent, paramètres de la plateforme (Devis 14.1;
 * Contrat 10.19.03 à 10.19.05; ADR-0105). Une cible absente est « non fixée » : rien n'est calculé pour elle.
 *
 * <ul>
 *   <li>la <strong>prise en charge</strong> court depuis la réception : la cible générale de toute demande
 *       (Devis 14.1 : deux heures ouvrables), et, une fois la demande qualifiée, celle de sa priorité — la plus
 *       proche des deux échéances fait foi;</li>
 *   <li>la <strong>résolution</strong> court depuis la prise en charge (« retour d'appel », Contrat 10.19.05), selon
 *       la priorité : sans priorité ni prise en charge, elle n'a pas commencé.</li>
 * </ul>
 *
 * @param delaiDeReouverture vide : une demande se rouvre tant qu'elle n'est pas fermée
 */
public record ReglesDuSoutien(CalendrierDeSoutien calendrier, Optional<DelaiCible> priseEnChargeGenerale,
                              Map<PrioriteDeSoutien, DelaiCible> reponses,
                              Map<PrioriteDeSoutien, DelaiCible> resolutions, Optional<Duration> delaiDeReouverture) {

    public ReglesDuSoutien {
        if (calendrier == null || priseEnChargeGenerale == null || reponses == null || resolutions == null
                || delaiDeReouverture == null) {
            throw new RegleMetierViolee("refus.domaine.billetterie.regles-soutien-portent-leur-calendrier-leurs-cibles",
                    "Les règles du soutien portent leur calendrier et leurs cibles.");
        }
        if (delaiDeReouverture.filter(delai -> delai.isNegative() || delai.isZero()).isPresent()) {
            throw new RegleMetierViolee("refus.domaine.billetterie.delai-reouverture-duree-positive",
                    "Le délai de réouverture est une durée positive.");
        }
        reponses = copie(reponses);
        resolutions = copie(resolutions);
    }

    private static Map<PrioriteDeSoutien, DelaiCible> copie(Map<PrioriteDeSoutien, DelaiCible> cibles) {
        return Collections.unmodifiableMap(cibles.isEmpty() ? new EnumMap<>(PrioriteDeSoutien.class)
                : new EnumMap<>(cibles));
    }

    public Optional<DelaiCible> reponse(PrioriteDeSoutien priorite) {
        return Optional.ofNullable(reponses.get(priorite));
    }

    public Optional<DelaiCible> resolution(PrioriteDeSoutien priorite) {
        return Optional.ofNullable(resolutions.get(priorite));
    }

    /** Les deux délais de la demande, jugés à l'instant donné. */
    public EcheancesDuBillet evaluer(BilletDeSoutien billet, Instant maintenant) {
        Instant recu = billet.ouvertA();
        Optional<Instant> limiteDeReponse = Stream.concat(priseEnChargeGenerale.stream(),
                        billet.priorite().flatMap(this::reponse).stream())
                .map(cible -> cible.echeance(recu, calendrier)).min(Instant::compareTo);
        Optional<Instant> prise = billet.prisEnChargeA();
        Optional<Instant> limiteDeResolution = prise.flatMap(debut -> billet.priorite().flatMap(this::resolution)
                .map(cible -> cible.echeance(debut, calendrier)));
        return new EcheancesDuBillet(
                Echeance.evaluer(Optional.of(recu), limiteDeReponse, prise, maintenant),
                Echeance.evaluer(prise, limiteDeResolution, billet.resoluA(), maintenant));
    }
}
