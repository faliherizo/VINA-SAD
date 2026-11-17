--liquibase formatted sql

--changeset vina:018-consentement-milieu-de-vie contextFilter:demo
--comment: Un membre du personnel de résidence autorisé par un troisième usager.
-- ---------------------------------------------------------------------------
-- Le jeu de démonstration ne portait qu'un consentement, celui d'un proche
-- aidant. Le profil « personnel de milieu de vie » se connectait donc sur une
-- application dont chaque écran lui était refusé — non par défaut de la règle,
-- qui est juste (c'est le consentement, non le rôle, qui ouvre un dossier),
-- mais faute d'avoir donné à ce profil de quoi être démontré.
--
-- La portée diffère volontairement de celle du proche aidant : consultation et
-- saisie, mais pas de réception des alertes. Une résidence relève les mesures ;
-- l'alerte, elle, va à l'équipe de soins, qui est celle qui peut y répondre.
-- Deux consentements de portées différentes montrent que la portée est réelle
-- et non décorative.
-- ---------------------------------------------------------------------------
insert into consentement (id, usager_id, etablissement, beneficiaire, type_beneficiaire,
                          consultation_mesures, saisie_mesures, reception_notifications,
                          accorde_a, recueilli_par, revoque_a, motif_revocation)
values ('a0000000-0000-4000-8000-000000000002', '33333333-3333-4333-8333-333333333333', 'SQ-CN',
        'rpa.demonstration', 'PERSONNEL_MILIEU_VIE', true, true, false,
        current_timestamp - interval '6' day, 'pilote.demonstration', null, null);
