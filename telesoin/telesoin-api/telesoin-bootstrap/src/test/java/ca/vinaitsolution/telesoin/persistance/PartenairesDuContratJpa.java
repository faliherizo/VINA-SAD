package ca.vinaitsolution.telesoin.persistance;

import static ca.vinaitsolution.telesoin.persistance.DocumentationCliniqueDuContratJpa.a;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partenaire.Coordonnees;
import ca.vinaitsolution.telesoin.domain.partenaire.DepotMandats;
import ca.vinaitsolution.telesoin.domain.partenaire.DepotPartenaires;
import ca.vinaitsolution.telesoin.domain.partenaire.EntenteDePartenariat;
import ca.vinaitsolution.telesoin.domain.partenaire.FicheDuPartenaire;
import ca.vinaitsolution.telesoin.domain.partenaire.Mandat;
import ca.vinaitsolution.telesoin.domain.partenaire.Partenaire;
import ca.vinaitsolution.telesoin.domain.partenaire.Responsable;
import ca.vinaitsolution.telesoin.domain.partenaire.StatutDuPartenaire;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * Ce dont les contrats du lot h-6 (partenaires et facturation; US-609-h6, ADR-0229) ont besoin autour des dépôts
 * essayés, en plus de ce qu'apportent les lots précédents : des partenaires inscrits, leurs ententes et des mandats
 * confiés, que citent par clé étrangère presque toutes les tables du lot. Ils s'écrivent par les dépôts essayés
 * eux-mêmes, sous la portée de leur établissement.
 */
public interface PartenairesDuContratJpa extends PlanificationEtTerrainDuContratJpa {

    Coordonnees COORDONNEES = new Coordonnees("12, rue des Érables", "418-555-0101", "accueil@eesad.example");

    /** Les coordonnées d'un responsable : son téléphone et son courriel, sans adresse, que le répertoire ne garde pas. */
    Coordonnees JOINDRE = new Coordonnees(null, "418-555-0102", "direction@eesad.example");

    DepotPartenaires depotDesPartenaires();

    DepotMandats depotDesMandats();

    /** Le dépôt des partenaires, chaque appel restreint à l'établissement qu'il vise. */
    default DepotPartenaires partenaires() {
        return sousLaPortee(DepotPartenaires.class, depotDesPartenaires());
    }

    /** Le dépôt des mandats, chaque appel restreint à l'établissement qu'il vise. */
    default DepotMandats mandats() {
        return sousLaPortee(DepotMandats.class, depotDesMandats());
    }

    /** Une fiche de partenaire de ce type, pour ces services, sur ces territoires. */
    static FicheDuPartenaire fiche(String nom, IdentifiantValeur type, Set<IdentifiantValeur> services,
                                   Set<String> territoires) {
        return new FicheDuPartenaire(nom, type, COORDONNEES, territoires, services, Optional.of(12),
                List.of(new Responsable("Julie Roy", "Directrice", JOINDRE),
                        new Responsable("Marc Côté", "Adjoint", JOINDRE)), StatutDuPartenaire.ACTIF, null);
    }

    /** Un partenaire inscrit dans cet établissement, offrant ce service. */
    default Partenaire partenaireInscrit(IdentifiantEtablissement ici, String nom, IdentifiantValeur service) {
        Partenaire partenaire = Partenaire.inscrire(UUID.randomUUID(), ici, fiche(nom, valeur(ici, "type-partenaire"),
                Set.of(service), Set.of("Limoilou", "Vanier")), "pil.roy", a(0));
        partenaires().inscrire(partenaire);
        return partenaire;
    }

    /** Une entente de ce partenaire, couvrant ce service à compter du 1er janvier 2026. */
    default EntenteDePartenariat ententeInscrite(Partenaire partenaire, IdentifiantValeur service) {
        EntenteDePartenariat entente = new EntenteDePartenariat(UUID.randomUUID(), partenaire.identifiant(),
                partenaire.etablissement(), "E-" + UUID.randomUUID().toString().substring(0, 6), Set.of(service),
                LocalDate.of(2026, 1, 1), Optional.empty(), "pil.roy", a(1));
        partenaires().inscrireUneEntente(entente);
        return entente;
    }

    /** Un mandat confié à ce partenaire sous cette entente, pour cet usager, suivi par cette équipe. */
    default Mandat mandatConfie(EntenteDePartenariat entente, IdentifiantUsager usager, IdentifiantEquipe equipe,
                                int minutes) {
        Mandat mandat = new Mandat(UUID.randomUUID(), entente.etablissement(), entente.partenaire(),
                entente.identifiant(), UUID.randomUUID(), UUID.randomUUID(), usager, equipe,
                entente.services().iterator().next(), "chef.roy", a(minutes), Optional.empty());
        mandats().confier(mandat);
        return mandat;
    }
}
