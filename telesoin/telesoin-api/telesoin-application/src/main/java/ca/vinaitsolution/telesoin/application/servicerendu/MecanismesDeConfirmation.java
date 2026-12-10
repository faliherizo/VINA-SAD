package ca.vinaitsolution.telesoin.application.servicerendu;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.servicerendu.AucuneSignatureSurPlace;
import ca.vinaitsolution.telesoin.domain.servicerendu.ModeDeConfirmation;
import ca.vinaitsolution.telesoin.domain.servicerendu.OffreDeSignatureSurPlace;
import ca.vinaitsolution.telesoin.domain.servicerendu.OccurrencePrevue;
import ca.vinaitsolution.telesoin.domain.servicerendu.PreuveDeConfirmation;
import ca.vinaitsolution.telesoin.domain.servicerendu.ReglesDesServicesRendus;
import ca.vinaitsolution.telesoin.domain.servicerendu.SignaturesSurPlace;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Le registre des mécanismes de confirmation (critère 7.6, ADR-0043). Un mécanisme est employable s'il
 * est livré, offert par l'établissement (paramètres du module) et permis à la personne sur cette
 * occurrence (permissions de ses rôles) : aucun n'est imposé à tous les contextes.
 */
final class MecanismesDeConfirmation {

    private final Map<ModeDeConfirmation, MecanismeDeConfirmation> parMode = new EnumMap<>(ModeDeConfirmation.class);
    private final SignaturesSurPlace surPlace;

    MecanismesDeConfirmation(List<MecanismeDeConfirmation> livres, SignaturesSurPlace surPlace) {
        livres.forEach(mecanisme -> parMode.put(mecanisme.mode(), mecanisme));
        this.surPlace = surPlace;
    }

    /**
     * Les trois mécanismes sans preuve, dont celui du partenaire sous mandat (critère 8.5, ADR-0047) : une composition
     * qui ne branche pas les outils des preuves n'offre qu'eux.
     */
    static MecanismesDeConfirmation livres() {
        return new MecanismesDeConfirmation(List.of(new ConfirmationParLIntervenant(), new SaisieAdministrative(),
                new ConfirmationParLePartenaire()), new AucuneSignatureSurPlace());
    }

    /**
     * Les six mécanismes livrés : les trois sans preuve, et les trois candidats de la question 7.6 du Devis
     * (ADR-0103) — signature de l'usager, géolocalisation, appel de confirmation —, chacun avec sa preuve.
     */
    static MecanismesDeConfirmation livres(OutilsDesPreuves outils) {
        return new MecanismesDeConfirmation(List.of(new ConfirmationParLIntervenant(), new SaisieAdministrative(),
                new ConfirmationParLePartenaire(), new SignatureDeLUsagerRecueillie(outils),
                new ConfirmationGeolocalisee(outils), new AppelDeConfirmationConsigne()), outils.surPlace());
    }

    /**
     * La signature sur place que l'établissement offre (ADR-0209), quand la signature de l'usager fait partie des
     * mécanismes que la personne peut employer.
     */
    Optional<OffreDeSignatureSurPlace> signatureSurPlace(ContexteAutorisation contexte,
                                                         List<ModeDeConfirmation> employables) {
        return employables.contains(ModeDeConfirmation.SIGNATURE_DE_L_USAGER)
                ? surPlace.offre(contexte.etablissement()) : Optional.empty();
    }

    /**
     * La preuve du mécanisme employé, produite avant que rien ne soit écrit (ADR-0103) : une preuve transmise à un
     * mécanisme qui n'en porte pas est refusée plutôt qu'ignorée.
     */
    Optional<PreuveDeConfirmation> preuve(ModeDeConfirmation mode, DemandeDePreuve demande) {
        if (!mode.exigeUnePreuve() && demande.preuve().isPresent()) {
            throw new RegleMetierViolee("refus.application.servicerendu.mecanisme-confirmation-porte-preuve",
                    "Ce mécanisme de confirmation ne porte pas de preuve.");
        }
        return parMode.get(mode).preuve(demande);
    }

    /** Les mécanismes que la personne peut employer sur cette occurrence. */
    List<ModeDeConfirmation> offerts(ContexteAutorisation contexte, OccurrencePrevue prevue,
                                     AccesAuxServicesRendus acces, ReglesDesServicesRendus regles) {
        return parMode.values().stream().filter(mecanisme -> regles.offre(mecanisme.mode()))
                .filter(mecanisme -> mecanisme.permet(contexte, prevue, acces))
                .map(MecanismeDeConfirmation::mode).toList();
    }

    /** Refuse le mécanisme que l'établissement n'offre pas (422), ou que la personne ne peut employer (403). */
    void exiger(ModeDeConfirmation mode, ContexteAutorisation contexte, OccurrencePrevue prevue,
                AccesAuxServicesRendus acces, ReglesDesServicesRendus regles) {
        regles.exigerOffert(mode);
        MecanismeDeConfirmation mecanisme = parMode.get(mode);
        if (mecanisme == null) {
            throw new RegleMetierViolee("refus.application.servicerendu.mecanisme-confirmation-offert-votre",
                    "Ce mécanisme de confirmation n'est pas offert dans votre établissement.");
        }
        if (!mecanisme.permet(contexte, prevue, acces)) {
            throw mecanisme.refus();
        }
    }
}
