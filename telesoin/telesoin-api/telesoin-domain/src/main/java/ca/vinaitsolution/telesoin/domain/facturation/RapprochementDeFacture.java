package ca.vinaitsolution.telesoin.domain.facturation;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * Le rapprochement d'une facture de prestataire avec l'autorisé et le réalisé (critère 9.1, ADR-0067) : chaque ligne
 * est confrontée à l'usager, au service, à l'entente et à son tarif, au mandat, et aux services réalisés ce jour-là;
 * ses écarts en ressortent. Fonction pure : le fuseau, où commence et finit un jour, est donné.
 */
public final class RapprochementDeFacture {

    private RapprochementDeFacture() {
    }

    /** Une ligne rapprochée : ses écarts, et le montant que le tarif attendait s'il en est un. */
    public record LigneRapprochee(LigneDeFacture ligne, Set<EcartDeFacture> ecarts, Optional<Long> montantAttendu) {

        public LigneRapprochee {
            ecarts = ecarts.isEmpty() ? Set.of() : Set.copyOf(EnumSet.copyOf(ecarts));
            montantAttendu = montantAttendu == null ? Optional.empty() : montantAttendu;
        }

        public boolean concorde() {
            return ecarts.isEmpty();
        }
    }

    public static List<LigneRapprochee> rapprocher(List<LigneDeFacture> lignes, FaitsDuPrestataire faits,
                                                   ZoneId fuseau) {
        Set<String> vues = new HashSet<>();
        List<LigneRapprochee> rapprochees = new ArrayList<>();
        for (LigneDeFacture ligne : lignes) {
            EnumSet<EcartDeFacture> ecarts = EnumSet.noneOf(EcartDeFacture.class);
            if (!vues.add(ligne.cle()) || faits.dejaFactures().contains(ligne.cle())) {
                ecarts.add(EcartDeFacture.EN_DOUBLE);
            }
            Optional<IdentifiantUsager> usager = Optional.ofNullable(faits.usagers().get(ligne.nam()));
            Optional<IdentifiantValeur> service = Optional.ofNullable(faits.services().get(ligne.codeDeService()));
            if (usager.isEmpty()) {
                ecarts.add(EcartDeFacture.USAGER_INCONNU);
            }
            Optional<Long> attendu = Optional.empty();
            if (service.isEmpty()) {
                ecarts.add(EcartDeFacture.SERVICE_INCONNU);
            } else {
                attendu = tarif(ligne, service.get(), faits, ecarts);
                usager.ifPresent(qui -> realisation(ligne, qui, service.get(), faits, fuseau, ecarts));
            }
            rapprochees.add(new LigneRapprochee(ligne, ecarts, attendu));
        }
        return rapprochees;
    }

    private static Optional<Long> tarif(LigneDeFacture ligne, IdentifiantValeur service, FaitsDuPrestataire faits,
                                        Set<EcartDeFacture> ecarts) {
        if (faits.couvertures().stream().noneMatch(couverture -> couverture.couvre(service, ligne.jour()))) {
            ecarts.add(EcartDeFacture.HORS_ENTENTE);
        }
        Optional<Tarif> tarif = faits.tarifs().stream().filter(candidat -> candidat.couvre(service, ligne.jour()))
                .findFirst();
        if (tarif.isEmpty()) {
            ecarts.add(EcartDeFacture.TARIF_ABSENT);
            return Optional.empty();
        }
        if (ligne.unite().filter(unite -> unite != tarif.get().unite()).isPresent()) {
            ecarts.add(EcartDeFacture.UNITE_DIFFERENTE);
        }
        long attendu = tarif.get().montant(ligne.quantite());
        if (attendu != ligne.montantEnCents()) {
            ecarts.add(EcartDeFacture.MONTANT_HORS_TARIF);
        }
        return Optional.of(attendu);
    }

    private static void realisation(LigneDeFacture ligne, IdentifiantUsager usager, IdentifiantValeur service,
                                    FaitsDuPrestataire faits, ZoneId fuseau, Set<EcartDeFacture> ecarts) {
        Instant debut = ligne.jour().atStartOfDay(fuseau).toInstant();
        Instant fin = ligne.jour().plusDays(1).atStartOfDay(fuseau).toInstant();
        boolean autorise = faits.autorisations().stream().anyMatch(mandat -> mandat.usager().equals(usager)
                && mandat.service().equals(service) && mandat.du().isBefore(fin)
                && mandat.au().filter(fini -> !fini.isAfter(debut)).isEmpty());
        if (!autorise) {
            ecarts.add(EcartDeFacture.NON_AUTORISE);
        }
        List<FaitsDuPrestataire.Realise> realises = faits.realises().stream().filter(realise -> realise.usager()
                .equals(usager) && realise.service().equals(service) && realise.jour().equals(ligne.jour())).toList();
        if (realises.isEmpty()) {
            ecarts.add(EcartDeFacture.NON_REALISE);
            return;
        }
        Optional<UniteDeTarif> unite = faits.tarifs().stream().filter(tarif -> tarif.couvre(service, ligne.jour()))
                .map(Tarif::unite).findFirst();
        // Une quantité convertie (minutes) se compare au centième, comme le réalisé.
        BigDecimal facturee = ligne.quantite().setScale(2, RoundingMode.HALF_UP);
        unite.map(laUnite -> quantite(realises, laUnite)).filter(realisee -> facturee.compareTo(realisee) > 0)
                .ifPresent(excedent -> ecarts.add(EcartDeFacture.QUANTITE_EXCEDENTAIRE));
    }

    /** La quantité réalisée dans l'unité du tarif : les heures, au centième, ou le nombre de visites. */
    static BigDecimal quantite(List<FaitsDuPrestataire.Realise> realises, UniteDeTarif unite) {
        if (unite == UniteDeTarif.VISITE) {
            return BigDecimal.valueOf(realises.size());
        }
        long minutes = realises.stream().map(FaitsDuPrestataire.Realise::duree).mapToLong(Duration::toMinutes).sum();
        return BigDecimal.valueOf(minutes).divide(BigDecimal.valueOf(60), 2, RoundingMode.HALF_UP);
    }
}
