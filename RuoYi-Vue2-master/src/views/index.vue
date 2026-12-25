<template>
  <mc-dashboard v-if="isMc" />
  <classic-dashboard v-else />
</template>

<script>
import McDashboard from './McDashboard.vue'
import ClassicDashboard from './ClassicDashboard.vue'

export default {
  name: 'Index',
  components: { McDashboard, ClassicDashboard },
  computed: {
    isMc() {
      return this.$store.state.settings.themeStyle !== 'classic'
    }
  }
}
</script>
