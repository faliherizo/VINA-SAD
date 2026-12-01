package ca.vinaitsolution.telesoin.application.signature;

import ca.vinaitsolution.telesoin.application.donnees.Horodatage;
import ca.vinaitsolution.telesoin.application.suivi.PorteeDuDossier;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.signature.DepotDossiersDeSignature;
import ca.vinaitsolution.telesoin.domain.signature.DepotReglesDeSignature;
import ca.vinaitsolution.telesoin.domain.usager.DepotUsagers;
import java.time.LocalDate;
import java.time.ZoneId;

/**
 * Ce que les cas d'utilisation de la signature partagent (ADR-0041) : dépôts, registre des sources,
 * qualités des personnes, registre des usagers et portée d'équipe, horloge et calendrier.
 */
public record PortesDesSignatures(DepotDossiersDeSignature dossiers, DepotReglesDeSignature regles,
                                  SourcesDeDocuments sources, QualitesDesIntervenants qualites, DepotUsagers usagers,
                                  PorteeDuDossier portee, Horodatage horodatage) {

    /** L'usager existe dans l'établissement, et relève de la portée de cette permission (FONC-T01). */
    void exigerLUsager(ContexteAutorisation contexte, String permission, IdentifiantUsager usager) {
        usagers.parIdentifiant(contexte, usager).orElseThrow(() -> new RessourceIntrouvable("refus.application.signature.usager-introuvable",
                "Usager introuvable."));
        portee.exiger(contexte, permission, usager);
    }

    /** Le jour au calendrier de l'établissement : c'est lui qui choisit la règle en vigueur. */
    LocalDate aujourdHui(IdentifiantEtablissement etablissement) {
        return LocalDate.now(horodatage.horlogeDe(etablissement));
    }

    ZoneId fuseau(IdentifiantEtablissement etablissement) {
        return horodatage.horlogeDe(etablissement).getZone();
    }
}
