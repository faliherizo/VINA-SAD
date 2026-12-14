package ca.vinaitsolution.telesoin.application.usager;

import ca.vinaitsolution.telesoin.domain.consentement.AccesAuDossier;
import ca.vinaitsolution.telesoin.domain.consentement.SituationDeLUsager;
import ca.vinaitsolution.telesoin.domain.partage.CalendrierDesEtablissements;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.usager.DepotInaptitudes;
import ca.vinaitsolution.telesoin.domain.usager.GesteDuPersonnel;
import ca.vinaitsolution.telesoin.domain.usager.PolitiqueDeRepresentation;
import ca.vinaitsolution.telesoin.domain.usager.Usager;
import java.time.Clock;

/**
 * La situation de l'usager au jour de son établissement (US-646, ADR-0263) : son âge, le seuil retenu et l'inaptitude
 * consignée à sa fiche. C'est elle que lisent l'invitation de l'usager, l'accord de sa demande d'accès, la désignation
 * d'un représentant et le traitement quotidien des représentations; la décision, elle, reste à {@link AccesAuDossier}.
 */
public class SituationsDesUsagers {

    private final DepotInaptitudes inaptitudes;
    private final ReglesDeLaRepresentation regles;
    private final CalendrierDesEtablissements calendrier;

    public SituationsDesUsagers(DepotInaptitudes inaptitudes, ReglesDeLaRepresentation regles,
                                CalendrierDesEtablissements calendrier) {
        this.inaptitudes = inaptitudes;
        this.regles = regles;
        this.calendrier = calendrier;
    }

    public PolitiqueDeRepresentation politique(IdentifiantEtablissement etablissement) {
        return regles.retenue(etablissement);
    }

    /** Le geste de qui agit sous ce contexte, maintenant, au jour de son établissement. */
    public GesteDuPersonnel geste(ContexteAutorisation contexte) {
        Clock horloge = calendrier.horlogeDe(contexte.etablissement());
        return new GesteDuPersonnel(contexte.identifiantUtilisateur(), horloge.instant(),
                java.time.LocalDate.now(horloge));
    }

    public SituationDeLUsager de(ContexteAutorisation contexte, Usager fiche) {
        return SituationDeLUsager.de(fiche.dateDeNaissance(), calendrier.aujourdHui(contexte.etablissement()),
                politique(contexte.etablissement()).seuil(),
                inaptitudes.enVigueur(contexte, fiche.identifiant()).isPresent());
    }

    /** La première voie de l'accès au dossier : l'usager apte, au-delà du seuil, a son propre compte. */
    public void exigerQueLUsagerAgisseLuiMeme(ContexteAutorisation contexte, Usager fiche) {
        AccesAuDossier.exigerQueLUsagerAgisseLuiMeme(de(contexte, fiche));
    }
}
