package com.innercom.di

import com.innercom.core.domain.audio.AudioCapture
import com.innercom.core.domain.audio.AudioCodecFactory
import com.innercom.core.domain.audio.AudioPlayback
import com.innercom.core.domain.audio.AudioReceiver
import com.innercom.core.domain.audio.AudioTransmitter
import com.innercom.core.domain.audio.ApplyAudioOutputUseCase
import com.innercom.core.domain.audio.AudioOutputRepository
import com.innercom.core.domain.audio.AudioOutputRouter
import com.innercom.core.domain.audio.LocalAudioState
import com.innercom.core.domain.audio.AudioInterruptions
import com.innercom.core.domain.session.HandleAudioInterruptionsUseCase
import com.innercom.core.domain.session.IntercomRuntime
import com.innercom.data.audio.AndroidAudioInterruptions
import com.innercom.core.domain.session.TalkController
import com.innercom.service.IntercomLifecycle
import com.innercom.service.IntercomSwitch
import com.innercom.service.MicrophonePermissionListener
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import com.innercom.core.domain.audio.ObserveAudioOutputUseCase
import com.innercom.core.domain.audio.SelectAudioOutputUseCase
import com.innercom.data.audio.AndroidAudioRouter
import com.innercom.data.settings.DataStoreAudioOutputRepository
import com.innercom.core.domain.audio.ObserveActiveTalkUseCase
import com.innercom.core.domain.audio.ObserveMutedUseCase
import com.innercom.core.domain.audio.RunIncomingTalkCuesUseCase
import com.innercom.core.domain.feedback.FeedbackOutput
import com.innercom.core.domain.feedback.TalkFeedback
import com.innercom.core.domain.settings.FeedbackSettingsRepository
import com.innercom.data.feedback.AndroidFeedbackOutput
import com.innercom.data.settings.DataStoreFeedbackSettingsRepository
import com.innercom.core.domain.audio.SetMutedUseCase
import com.innercom.core.domain.audio.SkipIncomingTalkUseCase
import com.innercom.core.domain.audio.TalkTargetSelector
import com.innercom.core.domain.audio.RunAudioReceiverUseCase
import com.innercom.core.domain.audio.TransmitAudioUseCase
import com.innercom.core.domain.settings.AudioSettingsRepository
import com.innercom.data.audio.AndroidAudioCapture
import com.innercom.data.audio.AndroidAudioPlayback
import com.innercom.data.audio.AudioDispatchers
import com.innercom.core.domain.permission.LocalNetworkAccess
import com.innercom.data.codec.OpusCodecFactory
import com.innercom.data.permission.AndroidLocalNetworkAccess
import com.innercom.data.settings.DataStoreAudioSettingsRepository
import com.innercom.core.domain.discovery.DiscoveryEngine
import com.innercom.core.domain.discovery.ObservePeersUseCase
import com.innercom.core.domain.discovery.PeerDirectory
import com.innercom.core.domain.discovery.PeerDiscoveryEngine
import com.innercom.core.domain.discovery.RunPeerDiscoveryUseCase
import com.innercom.core.domain.discovery.ServiceDiscovery
import com.innercom.core.domain.identity.DeviceIdentityRepository
import com.innercom.core.domain.identity.DeviceNameGenerator
import com.innercom.core.domain.identity.DeviceNameValidator
import com.innercom.core.domain.identity.InitializeDeviceIdentityUseCase
import com.innercom.core.domain.identity.StartDeviceIdentityUseCase
import com.innercom.core.domain.network.LocalNetworkConnection
import com.innercom.core.domain.permission.BatteryOptimization
import com.innercom.core.domain.settings.GeneralSettingsRepository
import com.innercom.core.domain.settings.ObserveFeedbackSettingsUseCase
import com.innercom.core.domain.settings.ObserveGeneralSettingsUseCase
import com.innercom.core.domain.settings.PreviewToneUseCase
import com.innercom.core.domain.settings.UpdateFeedbackSettingsUseCase
import com.innercom.core.domain.settings.UpdateGeneralSettingsUseCase
import com.innercom.data.network.AndroidLocalNetworkConnection
import com.innercom.data.power.AndroidBatteryOptimization
import com.innercom.data.settings.DataStoreGeneralSettingsRepository
import com.innercom.presentation.onboarding.AndroidOnboardingRequirements
import com.innercom.presentation.onboarding.OnboardingRequirements
import com.innercom.presentation.onboarding.OnboardingViewModel
import com.innercom.presentation.settings.SettingsViewModel
import com.innercom.core.domain.identity.ObserveDeviceIdentityUseCase
import com.innercom.core.domain.identity.RenameDeviceUseCase
import com.innercom.core.domain.settings.NetworkSettingsRepository
import com.innercom.core.domain.time.Clock
import com.innercom.core.domain.time.MonotonicClock
import com.innercom.core.domain.transport.PacketTransport
import com.innercom.core.logging.Logger
import com.innercom.data.discovery.MulticastLockHolder
import com.innercom.data.discovery.NsdServiceDiscovery
import com.innercom.data.identity.DataStoreDeviceIdentityRepository
import com.innercom.data.logging.AndroidLogger
import com.innercom.data.settings.DataStoreNetworkSettingsRepository
import com.innercom.data.settings.settingsDataStore
import com.innercom.data.transport.BroadcastAddressProvider
import com.innercom.data.transport.UdpPacketTransport
import com.innercom.presentation.main.MainViewModel
import com.innercom.presentation.talk.TalkViewModel
import org.koin.android.ext.koin.androidContext
import org.koin.core.module.dsl.factoryOf
import org.koin.core.module.dsl.singleOf
import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.module

val dataModule = module {
    single<Logger> { AndroidLogger() }
    /** App-wide scope for the intercom runtime; outlives screens so the service can keep it running. */
    single { CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate) }
    single { IntercomLifecycle(androidContext(), get(), get()) }
    single<MicrophonePermissionListener> { get<IntercomLifecycle>() }
    single<IntercomSwitch> { get<IntercomLifecycle>() }
    single { androidContext().settingsDataStore }
    single<DeviceIdentityRepository> { DataStoreDeviceIdentityRepository(get(), get()) }
    single<NetworkSettingsRepository> { DataStoreNetworkSettingsRepository(get(), get()) }
    singleOf(::BroadcastAddressProvider)
    single<PacketTransport> { UdpPacketTransport(get(), get()) }
    single { MulticastLockHolder(androidContext()) }
    single<ServiceDiscovery> { NsdServiceDiscovery(androidContext(), get(), get()) }
    single<LocalNetworkAccess> { AndroidLocalNetworkAccess(androidContext()) }
    single<AudioSettingsRepository> { DataStoreAudioSettingsRepository(get(), get()) }
    single { AudioDispatchers() }
    single<AudioCodecFactory> { OpusCodecFactory() }
    single { AndroidAudioRouter(androidContext(), get()) }
    single<AudioOutputRouter> { get<AndroidAudioRouter>() }
    single<AudioOutputRepository> { DataStoreAudioOutputRepository(get(), get()) }
    single<AudioCapture> { AndroidAudioCapture(androidContext(), get(), get<AudioDispatchers>().capture, get()) }
    single<AudioPlayback> { AndroidAudioPlayback(get(), get()) }
    single<FeedbackSettingsRepository> { DataStoreFeedbackSettingsRepository(get(), get()) }
    single<GeneralSettingsRepository> { DataStoreGeneralSettingsRepository(get(), get()) }
    single<BatteryOptimization> { AndroidBatteryOptimization(androidContext()) }
    single<LocalNetworkConnection> { AndroidLocalNetworkConnection(androidContext()) }
    single<FeedbackOutput> { AndroidFeedbackOutput(androidContext(), get(), get()) }
}

val domainModule = module {
    single<Clock> { MonotonicClock }
    singleOf(::PeerDirectory)
    singleOf(::LocalAudioState)
    singleOf(::TalkTargetSelector)
    singleOf(::TalkFeedback)
    single { TalkController(get(), get(), get(), get(), get(), get(), get()) }
    single<AudioInterruptions> { AndroidAudioInterruptions(androidContext(), get()) }
    factoryOf(::HandleAudioInterruptionsUseCase)
    single { IntercomRuntime(get(), get(), get(), get(), get(), get(), get(), get()) }
    single<PeerDiscoveryEngine> { DiscoveryEngine(get(), get(), get(), get(), get(), get()) }
    factory { DeviceNameGenerator() }
    factoryOf(::DeviceNameValidator)
    factoryOf(::InitializeDeviceIdentityUseCase)
    factoryOf(::StartDeviceIdentityUseCase)
    factoryOf(::ObserveFeedbackSettingsUseCase)
    factoryOf(::UpdateFeedbackSettingsUseCase)
    factoryOf(::PreviewToneUseCase)
    factoryOf(::ObserveGeneralSettingsUseCase)
    factoryOf(::UpdateGeneralSettingsUseCase)
    factoryOf(::ObserveDeviceIdentityUseCase)
    factoryOf(::RenameDeviceUseCase)
    factoryOf(::RunPeerDiscoveryUseCase)
    factoryOf(::ObservePeersUseCase)
    single { AudioTransmitter(get(), get(), get(), get(), get(), get<AudioDispatchers>().capture) }
    single { AudioReceiver(get(), get(), get(), get(), get(), get<AudioDispatchers>().playback) }
    factoryOf(::TransmitAudioUseCase)
    factoryOf(::RunAudioReceiverUseCase)
    factoryOf(::ObserveActiveTalkUseCase)
    factoryOf(::RunIncomingTalkCuesUseCase)
    factoryOf(::ObserveAudioOutputUseCase)
    factoryOf(::SelectAudioOutputUseCase)
    factoryOf(::ApplyAudioOutputUseCase)
    factoryOf(::SetMutedUseCase)
    factoryOf(::SkipIncomingTalkUseCase)
    factoryOf(::ObserveMutedUseCase)
}

val presentationModule = module {
    viewModelOf(::MainViewModel)
    viewModelOf(::TalkViewModel)
    viewModelOf(::OnboardingViewModel)
    viewModelOf(::SettingsViewModel)
    single<OnboardingRequirements> { AndroidOnboardingRequirements(androidContext(), get(), get()) }
}

val appModules = listOf(dataModule, domainModule, presentationModule)
