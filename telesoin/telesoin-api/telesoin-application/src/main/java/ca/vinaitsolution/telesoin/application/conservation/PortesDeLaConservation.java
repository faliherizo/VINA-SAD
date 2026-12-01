package ca.vinaitsolution.telesoin.application.conservation;

import ca.vinaitsolution.telesoin.application.donnees.Horodatage;
import ca.vinaitsolution.telesoin.domain.conservation.CalendrierDeConservation;
import ca.vinaitsolution.telesoin.domain.conservation.CategorieDeConservation;
import ca.vinaitsolution.telesoin.domain.conservation.DepotArchives;
import ca.vinaitsolution.telesoin.domain.conservation.DepotCalendrierDeConservation;
import ca.vinaitsolution.telesoin.domain.conservation.DepotEpurations;
import ca.vinaitsolution.telesoin.domain.conservation.DepotGelsDeConservation;
import ca.vinaitsolution.telesoin.domain.conservation.FaitsDeConservation;
import ca.vinaitsolution.telesoin.domain.conservation.ReglagesDeLArchivage;
import ca.vinaitsolution.telesoin.domain.conservation.RepereurDEcheances;
import ca.vinaitsolution.telesoin.domain.conservation.Reperage;
import ca.vinaitsolution.telesoin.domain.conservation.SituationDeLaConservation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import java.time.Clock;
import java.time.LocalDate;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Les ports de la conservation, reçus ensemble par ses cas d'utilisation (ADR-0036), avec
 * l'horodatage : l'horloge injectée et le calendrier de chaque établissement, dont le fuseau date
 * les échéances. Le registre des dossiers archivés (ADR-0092) dit au repérage ce qui n'est plus à archiver; les
 * réglages d'archivage de l'établissement (ADR-0138), pour combien de temps et vers quel lieu il archive.
 */
public record PortesDeLaConservation(DepotCalendrierDeConservation calendrier, DepotGelsDeConservation gels,
                                     DepotEpurations epurations, FaitsDeConservation faits,
                                     CategoriesDeConservation categories, Horodatage horodatage,
                                     DepotArchives archives, ReglagesDeLArchivage archivage) {

    /** L'horloge au fuseau de l'établissement. */
    Clock horlogeDe(IdentifiantEtablissement etablissement) {
        return horodatage.horlogeDe(etablissement);
    }

    /** Ce qui est échu aujourd'hui dans l'établissement, au calendrier de l'établissement. */
    Reperage reperer(IdentifiantEtablissement etablissement) {
        Clock horloge = horlogeDe(etablissement);
        return RepereurDEcheances.reperer(new SituationDeLaConservation(
                new CalendrierDeConservation(calendrier.de(etablissement)), categories.de(etablissement),
                gels.de(etablissement), faits.usagers(etablissement), faits.piecesJointes(etablissement),
                LocalDate.now(horloge), horloge.getZone(), archives.archives(etablissement).stream()
                .map(IdentifiantUsager::valeur).collect(Collectors.toSet())));
    }

    /** Une catégorie de l'établissement, ou 404 : son identifiant ne traverse pas les cloisons. */
    CategorieDeConservation categorie(IdentifiantEtablissement etablissement, UUID identifiant) {
        IdentifiantValeur vise = new IdentifiantValeur(identifiant);
        return categories.de(etablissement).stream().filter(categorie -> categorie.id().equals(vise)).findFirst()
                .orElseThrow(() -> new RessourceIntrouvable("refus.application.conservation.aucune-categorie-conservation-etablissement",
                        "Aucune catégorie de conservation « {{identifiant}} » dans cet établissement.",
                        ParametreDeRefus.texte("identifiant", String.valueOf(identifiant))));
    }
}
