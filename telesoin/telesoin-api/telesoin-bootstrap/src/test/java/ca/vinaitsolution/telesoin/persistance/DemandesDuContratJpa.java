package ca.vinaitsolution.telesoin.persistance;

import ca.vinaitsolution.telesoin.domain.cyclevie.PositionDansLeCycle;
import ca.vinaitsolution.telesoin.domain.demande.DemandeDeService;
import ca.vinaitsolution.telesoin.domain.demande.DepotDemandes;
import ca.vinaitsolution.telesoin.domain.demande.NatureDeDemande;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import java.time.Instant;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * Les demandes de services dont les contrats du lot h-1 ont besoin (US-609-h1, ADR-0229) : un service et ses
 * priorités dans un établissement neuf, et des demandes reçues, écrites par le dépôt des demandes de l'application,
 * chaque appel sous la portée de son établissement.
 */
public interface DemandesDuContratJpa extends BaseDuContratJpa {

    Instant RECUE = Instant.parse("2026-11-02T13:00:00Z");

    /** Le dépôt des demandes de l'application démarrée. */
    DepotDemandes depotDesDemandes();

    default DepotDemandes demandes() {
        return sousLaPortee(DepotDemandes.class, depotDesDemandes());
    }

    static ContexteAutorisation dans(IdentifiantEtablissement etablissement) {
        return new ContexteAutorisation("essai.contrat", etablissement, Set.of(), Set.of());
    }

    /** Le service d'un établissement et ses priorités : urgente (rang 1), régulière (rang 2), sans rang. */
    record Service(IdentifiantEtablissement etablissement, IdentifiantValeur service, IdentifiantValeur urgente,
                   IdentifiantValeur reguliere, IdentifiantValeur sansRang, IdentifiantValeur provenance) {
    }

    default Service service(IdentifiantEtablissement ici) {
        return new Service(ici, valeurDeReferentiel(ici, "service-offert", null),
                valeurDeReferentiel(ici, "priorite-de-demande", 1), valeurDeReferentiel(ici, "priorite-de-demande", 2),
                valeurDeReferentiel(ici, "priorite-de-demande", null),
                valeurDeReferentiel(ici, "provenance-de-demande", null));
    }

    /** Ce qu'une demande du contrat varie : priorité, équipe, heure de réception, nature, échéance, territoire. */
    record Variante(IdentifiantValeur priorite, IdentifiantEquipe equipe, int heure, NatureDeDemande nature,
                    Instant echeance, String territoire) {

        static Variante de(IdentifiantValeur priorite, IdentifiantEquipe equipe, int heure) {
            return new Variante(priorite, equipe, heure, NatureDeDemande.NOUVELLE, null, null);
        }

        Variante nature(NatureDeDemande autre) {
            return new Variante(priorite, equipe, heure, autre, echeance, territoire);
        }

        Variante echeance(Instant autre) {
            return new Variante(priorite, equipe, heure, nature, autre, territoire);
        }

        Variante territoire(String autre) {
            return new Variante(priorite, equipe, heure, nature, echeance, autre);
        }
    }

    /** Une demande de cet usager, telle que relue de la base, sans ligne d'historique à ajouter. */
    default DemandeDeService demande(Service s, IdentifiantUsager usager, Variante v) {
        Instant recue = RECUE.plusSeconds(3_600L * v.heure());
        DemandeDeService.Priorisation priorisation = new DemandeDeService.Priorisation(v.priorite(), v.echeance());
        DemandeDeService.Reception reception = new DemandeDeService.Reception(UUID.randomUUID(), usager,
                s.etablissement(), new DemandeDeService.Rattachements(s.service(), Optional.empty(),
                Optional.ofNullable(v.territoire()), s.provenance()), priorisation, "Soins de plaie", null, v.equipe(),
                recue);
        return DemandeDeService.reconstituer(reception, new DemandeDeService.EtatPersiste(priorisation, v.equipe(),
                null, null, v.nature(), new PositionDansLeCycle("RECUE", 1), null));
    }

    /** Une demande reçue et enregistrée. */
    default DemandeDeService recue(Service s, Variante v) {
        DemandeDeService demande = demande(s, new IdentifiantUsager(UUID.randomUUID()), v);
        demandes().enregistrer(demande);
        return demande;
    }
}
