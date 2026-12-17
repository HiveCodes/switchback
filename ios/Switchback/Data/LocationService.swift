import CoreLocation
import Observation
import SwitchbackKit

/// Thin wrapper over `CLLocationManager`: authorisation, last known fix, and a callback for track updates.
@Observable
final class LocationService: NSObject, CLLocationManagerDelegate {
    private(set) var authorization: CLAuthorizationStatus
    private(set) var lastLocation: CLLocation?
    @ObservationIgnored var onLocation: ((CLLocation) -> Void)?
    @ObservationIgnored private let manager = CLLocationManager()

    override init() {
        authorization = .notDetermined
        super.init()
        authorization = manager.authorizationStatus
        manager.delegate = self
        manager.desiredAccuracy = kCLLocationAccuracyBest
        manager.distanceFilter = 5
        manager.activityType = .fitness
    }

    var isAuthorized: Bool { authorization == .authorizedWhenInUse || authorization == .authorizedAlways }
    var isDenied: Bool { authorization == .denied || authorization == .restricted }
    var coordinate: Coordinate? {
        lastLocation.map { Coordinate(lat: $0.coordinate.latitude, lng: $0.coordinate.longitude) }
    }

    func requestAccess() {
        if authorization == .notDetermined { manager.requestWhenInUseAuthorization() } else if isAuthorized { manager.requestLocation() }
    }

    func startUpdates() {
        requestAccess()
        if isAuthorized { manager.startUpdatingLocation() }
    }

    func stopUpdates() { manager.stopUpdatingLocation() }

    func locationManagerDidChangeAuthorization(_ manager: CLLocationManager) {
        authorization = manager.authorizationStatus
        if isAuthorized { manager.requestLocation() }
    }

    func locationManager(_ manager: CLLocationManager, didUpdateLocations locations: [CLLocation]) {
        for location in locations where location.horizontalAccuracy >= 0 {
            lastLocation = location
            onLocation?(location)
        }
    }

    func locationManager(_ manager: CLLocationManager, didFailWithError error: Error) {}
}
