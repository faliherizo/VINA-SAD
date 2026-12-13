package ca.vinaitsolution.telesoin.persistance;

import ca.vinaitsolution.telesoin.application.tournee.ContratDuDepotDesAttestationsHorsLigne;
import ca.vinaitsolution.telesoin.application.usager.ContratDuDepotDesMilieuxDeVie;
import ca.vinaitsolution.telesoin.domain.consentement.DepotDeclarationsDeConsentement;
import ca.vinaitsolution.telesoin.domain.demarrage.DepotRapportsDeDemarrage;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.piecejointe.DepotPiecesJointes;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.domain.tournee.DepotAttestationsDeSignatureHorsLigne;
import ca.vinaitsolution.telesoin.domain.usager.DepotConsignesDeSecurite;
import ca.vinaitsolution.telesoin.domain.usager.DepotMilieuxDeVie;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.springframework.beans.factory.annotation.Autowired;

/**
 * Contrat des dépôts JPA du dossier de l'usager, sur SQL Server réel (US-609-h3, ADR-0229) : consignes, consentements,
 * pièces jointes et rapports de démarrage; milieux de vie et attestations hors ligne par leur contrat commun aux
 * doubles en mémoire, chaque appel sous la portée de l'établissement qu'il vise.
 */
@DisplayName("Dépôts JPA du dossier de l'usager sur SQL Server : contrat commun aux SGBD")
class DepotsDuDossierDeLUsagerJpaSurSqlServerTest extends ContratJpaSurSqlServer implements ContratDuDossierDeLUsager {

    @Autowired private DepotConsignesDeSecurite consignes;
    @Autowired private DepotDeclarationsDeConsentement declarations;
    @Autowired private DepotPiecesJointes pieces;
    @Autowired private DepotRapportsDeDemarrage rapports;
    @Autowired private DepotMilieuxDeVie milieux;
    @Autowired private DepotAttestationsDeSignatureHorsLigne attestations;

    @Override
    public DepotConsignesDeSecurite depotDesConsignes() {
        return consignes;
    }

    @Override
    public DepotDeclarationsDeConsentement depotDesDeclarations() {
        return declarations;
    }

    @Override
    public DepotPiecesJointes depotDesPieces() {
        return pieces;
    }

    @Override
    public DepotRapportsDeDemarrage depotDesRapports() {
        return rapports;
    }

    @Nested
    @DisplayName("Contrat du dépôt des milieux de vie")
    class MilieuxDeVie extends ContratDuDepotDesMilieuxDeVie {

        @Override
        protected DepotMilieuxDeVie depot() {
            return sousLaPortee(DepotMilieuxDeVie.class, milieux);
        }

        @Override
        protected IdentifiantEtablissement etablissement() {
            return etablissementNeuf();
        }

        @Override
        protected IdentifiantUsager usager(IdentifiantEtablissement etablissement) {
            return usagerAuRegistre(etablissement, "Louise", "Roy");
        }

        @Override
        protected IdentifiantValeur type(IdentifiantEtablissement etablissement) {
            return valeur(etablissement, "milieu-de-vie");
        }
    }

    @Nested
    @DisplayName("Contrat du dépôt des attestations de signature hors ligne")
    class AttestationsHorsLigne extends ContratDuDepotDesAttestationsHorsLigne {

        @Override
        protected DepotAttestationsDeSignatureHorsLigne depot() {
            return sousLaPortee(DepotAttestationsDeSignatureHorsLigne.class, attestations);
        }

        @Override
        protected IdentifiantEtablissement etablissement() {
            return etablissementNeuf();
        }
    }
}
