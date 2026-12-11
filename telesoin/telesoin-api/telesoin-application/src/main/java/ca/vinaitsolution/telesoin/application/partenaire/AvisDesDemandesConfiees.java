package ca.vinaitsolution.telesoin.application.partenaire;

import ca.vinaitsolution.telesoin.domain.demande.DepotDemandes;
import ca.vinaitsolution.telesoin.domain.demande.EvenementDeDemande;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partenaire.Mandat;
import ca.vinaitsolution.telesoin.domain.partenaire.ModificationAAviser;
import ca.vinaitsolution.telesoin.domain.partenaire.NatureDAvis;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Stream;

/**
 * La priorité ou l'échéance d'une demande confiée, changée par l'établissement après qu'il l'a confiée (US-617,
 * ADR-0218), relue de l'historique en ajout seul de la demande, par le port des demandes. Ce qui a changé avant le
 * mandat ne concerne pas le partenaire : il l'a lu en acceptant.
 */
public class AvisDesDemandesConfiees implements SourceDesAvis {

    private static final Map<EvenementDeDemande.Nature, NatureDAvis> AVISEES = new EnumMap<>(Map.of(
            EvenementDeDemande.Nature.PRIORISATION, NatureDAvis.PRIORITE_DE_LA_DEMANDE_MODIFIEE,
            EvenementDeDemande.Nature.ECHEANCE, NatureDAvis.ECHEANCE_DE_LA_DEMANDE_MODIFIEE));

    private final DepotDemandes demandes;

    public AvisDesDemandesConfiees(DepotDemandes demandes) {
        this.demandes = demandes;
    }

    @Override
    public List<ModificationAAviser> modifications(ContexteAutorisation contexte, SuiviDuPartenaire suivi) {
        return suivi.mandats().stream().flatMap(mandat -> deLaDemande(contexte, mandat)).toList();
    }

    private Stream<ModificationAAviser> deLaDemande(ContexteAutorisation contexte, Mandat mandat) {
        return demandes.historique(contexte, mandat.demande()).stream()
                .filter(ligne -> ligne.imputation().consigneA().isAfter(mandat.confieLe()))
                .flatMap(ligne -> Optional.ofNullable(AVISEES.get(ligne.nature())).stream()
                        .map(nature -> new ModificationAAviser(nature, mandat.partenaire(), mandat.identifiant(),
                                ligne.imputation().consigneA())));
    }
}
