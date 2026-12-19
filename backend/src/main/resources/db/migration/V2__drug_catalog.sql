-- Drug catalog for CKD-MBD prescriptions (names from the Recommendations protocol deck).
-- Elemental calcium fractions: carbonate 40 % and acetate 25 % come from the protocol deck;
-- citrate 21 % is the standard pharmacological value (not stated in the deck).

INSERT INTO drug (code, name, drug_class, default_unit, elemental_calcium_fraction) VALUES
    ('CINACALCET',          'Cinacalcet',           'CINACALCET',            'mg',  NULL),
    ('CALCITRIOL',          'Calcitriol',           'CALCITRIOL',            'µg',  NULL),
    ('PARICALCITOL',        'Paricalcitol',         'VITAMIN_D_ANALOG',      'µg',  NULL),
    ('ALFACALCIDOL',        'Alfacalcidol',         'VITAMIN_D_ANALOG',      'µg',  NULL),
    ('DOXERCALCIFEROL',     'Doxercalciferol',      'VITAMIN_D_ANALOG',      'µg',  NULL),
    ('CALCIUM_CARBONATE',   'Calcium carbonate',    'CPB',                   'mg',  0.400),
    ('CALCIUM_ACETATE',     'Calcium acetate',      'CPB',                   'mg',  0.250),
    ('CALCIUM_CITRATE',     'Calcium citrate',      'CPB',                   'mg',  0.210),
    ('SEVELAMER',           'Sevelamer',            'NCPB',                  'mg',  NULL),
    ('LANTHANUM',           'Lanthanum carbonate',  'NCPB',                  'mg',  NULL),
    ('ERGOCALCIFEROL',      'Ergocalciferol',       'NUTRITIONAL_VITAMIN_D', 'IU',  NULL),
    ('CHOLECALCIFEROL',     'Cholecalciferol',      'NUTRITIONAL_VITAMIN_D', 'IU',  NULL);
