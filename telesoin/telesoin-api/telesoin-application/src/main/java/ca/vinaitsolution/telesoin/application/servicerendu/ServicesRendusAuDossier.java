package ca.vinaitsolution.telesoin.application.servicerendu;

import ca.vinaitsolution.telesoin.application.chronologie.LectureDUneRubrique;
import ca.vinaitsolution.telesoin.application.servicerendu.VuesDesServicesRendus.VueValeur;
import ca.vinaitsolution.telesoin.application.servicerendu.VuesDesServicesRendus.VueVersion;
import ca.vinaitsolution.telesoin.domain.chronologie.ComplementDElement;
import ca.vinaitsolution.telesoin.domain.chronologie.ElementDeChronologie;
import ca.vinaitsolution.telesoin.domain.chronologie.Prestation;
import ca.vinaitsolution.telesoin.domain.chronologie.RubriqueDuDossier;
import ca.vinaitsolution.telesoin.domain.chronologie.Signalement;
import ca.vinaitsolution.telesoin.domain.chronologie.SourceDeLaChronologie;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.plateforme.CleDeModule;
import ca.vinaitsolution.telesoin.domain.servicerendu.OccurrencePrevue;
import ca.vinaitsolution.telesoin.domain.servicerendu.Realisation;
import ca.vinaitsolution.telesoin.domain.servicerendu.ServiceRendu;
import ca.vinaitsolution.telesoin.domain.servicerendu.VersionDuServiceRendu;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.StringJoiner;

/**
 * Les services rendus à un usager dans la chronologie du dossier (critères 3.6 et 7.1 du Devis, ADR-0042,
 * ADR-0043) : ce qui a été fait chez lui, avec le service rendu et les tâches réalisées, que le filtre « acte
 * réalisé » cherche.
 *
 * <p>Sous les droits de la consultation des services rendus : la personne voit le service d'une occurrence
 * à laquelle elle a participé, ou dont sa portée couvre l'équipe — rien de plus que ce que l'écran des
 * services rendus lui aurait montré. Seule la version en vigueur se lit : une correction approuvée remplace
 * ce qu'elle corrige, et le dit; une correction en attente ne vaut pas encore.
 */
public class ServicesRendusAuDossier implements SourceDeLaChronologie {

    private static final RubriqueDuDossier RUBRIQUE = RubriqueDuDossier.SERVICE_RENDU;

    private final AccesAuxServicesRendus acces;

    public ServicesRendusAuDossier(SourcesDesServicesRendus sources) {
        this.acces = new AccesAuxServicesRendus(sources);
    }

    @Override
    public CleDeModule module() {
        return new CleDeModule(ReglesDesServicesRendusDeLEtablissement.MODULE);
    }

    @Override
    public Set<RubriqueDuDossier> rubriques() {
        return Set.of(RUBRIQUE);
    }

    @Override
    public boolean estLisible(ContexteAutorisation contexte, IdentifiantUsager usager) {
        return LectureDUneRubrique.estLisible(() -> AccesAuxServicesRendus.exigerLaConsultation(contexte));
    }

    @Override
    public List<ElementDeChronologie> elements(ContexteAutorisation contexte, IdentifiantUsager usager) {
        return LectureDUneRubrique.siLisible(() -> AccesAuxServicesRendus.exigerLaConsultation(contexte), () -> {
            List<Lu> lus = new ArrayList<>();
            for (ServiceRendu service : acces.sources().services().deLUsager(contexte, usager)) {
                acces.visible(contexte, service.entete().occurrence(), AccesAuxServicesRendus.CONSULTER)
                        .ifPresent(prevue -> lus.add(new Lu(service, prevue)));
            }
            LectureDesServicesRendus lecture = LectureDesServicesRendus.pour(acces, contexte,
                    lus.stream().map(Lu::prevue).toList());
            return lus.stream().map(lu -> element(lu, lecture)).toList();
        });
    }

    private static ElementDeChronologie element(Lu lu, LectureDesServicesRendus lecture) {
        ServiceRendu service = lu.service();
        VersionDuServiceRendu enVigueur = service.enVigueur();
        VueVersion vue = lecture.version(service, enVigueur);
        Instant effet = enVigueur.constat().realisation().map(Realisation::periode)
                .map(periode -> periode.debut()).orElse(lu.prevue().periode().debut());
        VersionDuServiceRendu confirmation = service.versions().get(0);
        ElementDeChronologie element = ElementDeChronologie.de(
                new ElementDeChronologie.Reference(service.identifiant().toString(), RUBRIQUE),
                new ElementDeChronologie.Contenu("%s — %s".formatted(vue.service().libelle(), vue.statut().libelle()),
                        detail(vue)),
                new ElementDeChronologie.Imputation(confirmation.signature().auteur(),
                        Optional.of(service.entete().equipe()), effet, confirmation.signature().le()))
                .porte(new Prestation(Optional.of(valeur(vue.service())),
                        vue.taches().stream().map(ServicesRendusAuDossier::valeur).toList()));
        if (enVigueur.numero() > 1) {
            element = element.signale(Signalement.CORRIGEE).complete(new ComplementDElement("Correction",
                    enVigueur.motifDeCorrection().orElseThrow(), enVigueur.signature().auteur(),
                    enVigueur.signature().le()));
        }
        return element;
    }

    private static String detail(VueVersion vue) {
        StringJoiner detail = new StringJoiner("\n");
        if (vue.debut() != null) {
            detail.add("Du %s au %s (%d min)".formatted(vue.debut(), vue.fin(), vue.dureeMinutes()));
            detail.add("Lieu : " + vue.lieu());
        }
        if (!vue.taches().isEmpty()) {
            detail.add("Tâches réalisées : " + String.join(", ", vue.taches().stream().map(VueValeur::libelle).toList()));
        }
        if (vue.motif() != null) {
            detail.add("Justification : " + vue.motif().libelle()
                    + (vue.precision() == null ? "" : " — " + vue.precision()));
        }
        return detail.toString();
    }

    private static Prestation.Valeur valeur(VueValeur vue) {
        return new Prestation.Valeur(vue.id(), vue.libelle());
    }

    private record Lu(ServiceRendu service, OccurrencePrevue prevue) {
    }
}
