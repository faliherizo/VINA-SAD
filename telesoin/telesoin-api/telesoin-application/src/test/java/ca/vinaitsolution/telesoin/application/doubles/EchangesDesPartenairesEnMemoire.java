package ca.vinaitsolution.telesoin.application.doubles;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partenaire.DepotPartagesDePieces;
import ca.vinaitsolution.telesoin.domain.partenaire.DepotPiecesDeposees;
import ca.vinaitsolution.telesoin.domain.partenaire.DepotServicesDeclares;
import ca.vinaitsolution.telesoin.domain.partenaire.PartageDePiece;
import ca.vinaitsolution.telesoin.domain.partenaire.PieceDeposeeParLePartenaire;
import ca.vinaitsolution.telesoin.domain.partenaire.ServiceDeclareParLePartenaire;
import ca.vinaitsolution.telesoin.domain.partenaire.ServicesRendusDesServicesDeclares;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Les pièces partagées, les pièces déposées et les services déclarés des mandats, en mémoire (ADR-0080, ADR-0089,
 * ADR-0081) : du plus récent au plus ancien, lus dans l'établissement du contexte, comme les dépôts JDBC.
 */
public final class EchangesDesPartenairesEnMemoire {

    private EchangesDesPartenairesEnMemoire() {
    }

    public static final class Partages implements DepotPartagesDePieces {

        private final List<PartageDePiece> tous = new ArrayList<>();

        @Override
        public void ajouter(PartageDePiece partage) {
            tous.add(0, partage);
        }

        @Override
        public void retirer(PartageDePiece retire) {
            tous.replaceAll(un -> un.identifiant().equals(retire.identifiant()) ? retire : un);
        }

        @Override
        public Optional<PartageDePiece> partage(ContexteAutorisation contexte, UUID identifiant) {
            return tous.stream().filter(un -> un.etablissement().equals(contexte.etablissement()))
                    .filter(un -> un.identifiant().equals(identifiant)).findFirst();
        }

        @Override
        public List<PartageDePiece> desMandats(ContexteAutorisation contexte, Collection<UUID> mandats) {
            return tous.stream().filter(un -> un.etablissement().equals(contexte.etablissement()))
                    .filter(un -> mandats.contains(un.mandat())).toList();
        }
    }

    public static final class Depots implements DepotPiecesDeposees {

        private final List<PieceDeposeeParLePartenaire> tous = new ArrayList<>();

        @Override
        public void ajouter(PieceDeposeeParLePartenaire depot) {
            tous.add(0, depot);
        }

        @Override
        public void decider(PieceDeposeeParLePartenaire decide) {
            tous.replaceAll(un -> un.identifiant().equals(decide.identifiant()) ? decide : un);
        }

        @Override
        public Optional<PieceDeposeeParLePartenaire> depot(ContexteAutorisation contexte, UUID identifiant) {
            return tous.stream().filter(un -> un.etablissement().equals(contexte.etablissement()))
                    .filter(un -> un.identifiant().equals(identifiant)).findFirst();
        }

        @Override
        public List<PieceDeposeeParLePartenaire> desMandats(ContexteAutorisation contexte, Collection<UUID> mandats) {
            return tous.stream().filter(un -> un.etablissement().equals(contexte.etablissement()))
                    .filter(un -> mandats.contains(un.mandat())).toList();
        }
    }

    public static final class Services implements DepotServicesDeclares {

        private final List<ServiceDeclareParLePartenaire> tous = new ArrayList<>();

        @Override
        public void declarer(ServiceDeclareParLePartenaire service) {
            tous.add(0, service);
        }

        @Override
        public void decider(ServiceDeclareParLePartenaire decide) {
            tous.replaceAll(un -> un.identifiant().equals(decide.identifiant()) ? decide : un);
        }

        @Override
        public void rattacher(ServiceDeclareParLePartenaire reconnu,
                              ServicesRendusDesServicesDeclares.Rattachement rattachement) {
            // Le rattachement à un service rendu n'est pas lu par les essais qui se servent de ce double.
        }

        @Override
        public Optional<ServiceDeclareParLePartenaire> service(ContexteAutorisation contexte, UUID identifiant) {
            return tous.stream().filter(un -> un.etablissement().equals(contexte.etablissement()))
                    .filter(un -> un.identifiant().equals(identifiant)).findFirst();
        }

        @Override
        public List<ServiceDeclareParLePartenaire> desMandats(ContexteAutorisation contexte,
                                                              Collection<UUID> mandats) {
            return tous.stream().filter(un -> un.etablissement().equals(contexte.etablissement()))
                    .filter(un -> mandats.contains(un.mandat())).toList();
        }
    }
}
