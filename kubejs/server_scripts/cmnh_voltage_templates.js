// Smithing recipes for the Cmnh voltage template chain.
// Each tier upgrades the previous template with a blank template and a
// machine hull. ULV is seeded by the vanilla netherite upgrade template.
// GTM 7.0.2 with highTierContent=false does not register UEV+ machine hulls,
// so UEV..MAX reuse the UHV machine hull instead.

ServerEvents.recipes(event => {
  const tiers = [
    { id: 'ulv', hull: 'ulv' },
    { id: 'lv', hull: 'lv' },
    { id: 'mv', hull: 'mv' },
    { id: 'hv', hull: 'hv' },
    { id: 'ev', hull: 'ev' },
    { id: 'iv', hull: 'iv' },
    { id: 'luv', hull: 'luv' },
    { id: 'zpm', hull: 'zpm' },
    { id: 'uv', hull: 'uv' },
    { id: 'uhv', hull: 'uhv' },
    { id: 'uev', hull: 'uhv' },
    { id: 'uiv', hull: 'uhv' },
    { id: 'uxv', hull: 'uhv' },
    { id: 'opv', hull: 'uhv' },
    { id: 'max', hull: 'uhv' }
  ];

  // Blank templates are cheap so the real cost of advancing is the machine hull.
  event.shaped('cmnh:blank_voltage_template', [
    ' P ',
    'PIP',
    ' P '
  ], {
    P: 'minecraft:paper',
    I: 'minecraft:iron_ingot'
  });

  tiers.forEach((tier, index) => {
    const previousTemplate = index === 0
      ? 'minecraft:netherite_upgrade_smithing_template'
      : `cmnh:${tiers[index - 1].id}_smithing_template`;

    event.smithing(
      `cmnh:${tier.id}_smithing_template`,
      previousTemplate,
      'cmnh:blank_voltage_template',
      `gtceu:${tier.hull}_machine_hull`
    );
  });
});
